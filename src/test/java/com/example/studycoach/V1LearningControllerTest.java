package com.example.studycoach;

import com.example.studycoach.ai.ClaudeGateway;
import com.example.studycoach.ai.OllamaClient;
import com.example.studycoach.ai.OpenAiGateway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class V1LearningControllerTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired DiagnosticService diagnostic;
    @MockitoBean OllamaClient ollama;
    @MockitoBean OpenAiGateway gpt;
    @MockitoBean ClaudeGateway claude;

    private static final String QUESTION = "인터페이스를 사용하면 테스트가 왜 쉬운가요?";
    private String payload(long cardId) { return "{\"conceptId\":"+cardId+",\"question\":\""+QUESTION+"\"}"; }

    @Test void activityShowsPracticeAndCompletedExamsButNotPendingAnswers() throws Exception {
        mvc.perform(get("/api/v1/activity?limit=10")).andExpect(status().isOk())
                .andExpect(jsonPath("$.attempts.length()").value(0))
                .andExpect(jsonPath("$.diagnostics.length()").value(0))
                .andExpect(jsonPath("$.days.length()").value(14));
        mvc.perform(post("/api/attempts").contentType(MediaType.APPLICATION_JSON)
                .content("{\"questionId\":102,\"choice\":2,\"reason\":\"계약에 의존\"}"))
                .andExpect(status().isCreated());
        DiagnosticService.Session exam = diagnostic.start();
        mvc.perform(get("/api/v1/activity")).andExpect(status().isOk())
                .andExpect(jsonPath("$.diagnostics.length()").value(0));
        List<DiagnosticService.Answer> answers = exam.questions().stream()
                .map(q -> new DiagnosticService.Answer(q.questionId(), 1)).toList();
        diagnostic.submit(exam.id(), answers);
        mvc.perform(get("/api/v1/activity?limit=2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.attempts.length()").value(1))
                .andExpect(jsonPath("$.attempts[0].learnerReason").value("계약에 의존"))
                .andExpect(jsonPath("$.diagnostics[0].id").value((int)exam.id()))
                .andExpect(jsonPath("$.diagnostics[0].total").value(3))
                .andExpect(jsonPath("$.days.length()").value(14))
                .andExpect(jsonPath("$.days[13].total").value(1));
        mvc.perform(get("/api/v1/activity?limit=0")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/activity?limit=31")).andExpect(status().isBadRequest());
    }

    @Test void invalidAndDisabledQuestionsFailWithoutModelOrStorage() throws Exception {
        mvc.perform(post("/api/v1/tutor").contentType(MediaType.APPLICATION_JSON)
                .content("{\"conceptId\":102,\"question\":\"   \"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/tutor").contentType(MediaType.APPLICATION_JSON)
                .content(payload(99999))).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/tutor").contentType(MediaType.APPLICATION_JSON)
                .content(payload(102))).andExpect(status().isServiceUnavailable());
        mvc.perform(get("/api/v1/tutor/history?limit=0")).andExpect(status().isBadRequest());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM v1_tutor_messages", Integer.class));
        verify(ollama, never()).explain(anyString(), anyString());
        verify(gpt, never()).respond(anyString(), anyString());
        verify(claude, never()).respond(anyString(), anyString());
    }

    @Test void optInUsesOnlyLocalCuratedCardAndHistoryPersistsResponse() throws Exception {
        when(ollama.ready()).thenReturn(true);
        when(ollama.model()).thenReturn("qwen3:4b");
        when(ollama.explain(anyString(), anyString())).thenReturn("계약에 의존하면 구현을 교체해 테스트할 수 있습니다.");
        mvc.perform(post("/api/v1/tutor").contentType(MediaType.APPLICATION_JSON)
                .content(payload(102)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.basis").value("INTERNAL_CONCEPT_CARD"))
                .andExpect(jsonPath("$.conceptTitle").value("인터페이스와 구현 분리"));
        mvc.perform(get("/api/v1/tutor/history?limit=5"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].conceptId").value(102))
                .andExpect(jsonPath("$[0].question").value(QUESTION))
                .andExpect(jsonPath("$[0].answer").isNotEmpty());
        verify(ollama, times(1)).explain(anyString(), org.mockito.ArgumentMatchers.contains(QUESTION));
        verify(gpt, never()).respond(anyString(), anyString());
        verify(claude, never()).respond(anyString(), anyString());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM v1_tutor_messages", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM attempts", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM diagnostic_sessions", Integer.class));
    }

    @Test void failedLocalModelDoesNotStoreOrInvokePaidModels() throws Exception {
        when(ollama.ready()).thenReturn(true);
        when(ollama.explain(anyString(), anyString())).thenThrow(new ResponseStatusException(SERVICE_UNAVAILABLE, "로컬 모델 오류"));
        mvc.perform(post("/api/v1/tutor").contentType(MediaType.APPLICATION_JSON)
                .content(payload(102))).andExpect(status().isServiceUnavailable());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM v1_tutor_messages", Integer.class));
        verify(gpt, never()).respond(anyString(), anyString());
        verify(claude, never()).respond(anyString(), anyString());
    }
}
