package com.example.studycoach.v8;

import com.example.studycoach.ai.ClaudeGateway;
import com.example.studycoach.ai.OpenAiGateway;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class InterviewControllerTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper mapper;
    @MockitoBean OpenAiGateway gpt;
    @MockitoBean ClaudeGateway claude;

    private static final String START = "{\"conceptId\":101,\"consentToExternalAI\":true}";
    private static final String ANSWER = "{\"answer\":\"매개변수 개수나 타입에 따라 같은 이름의 메서드를 호출할 수 있습니다.\",\"consentToExternalAI\":true}";

    @Test
    void noConsentOrKeysCannotTriggerAnyPaidCalls() throws Exception {
        mvc.perform(post("/api/v8/interviews").contentType(MediaType.APPLICATION_JSON)
                .content("{\"conceptId\":101,\"consentToExternalAI\":false}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v8/interviews").contentType(MediaType.APPLICATION_JSON).content(START))
                .andExpect(status().isServiceUnavailable());
        verify(gpt, never()).respond(anyString(), anyString());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM interview_requests", Integer.class));
    }

    @Test
    void asksWithGptThenEvaluatesOnceWithClaudeAndStoresLocalFeedback() throws Exception {
        when(gpt.ready()).thenReturn(true);
        when(claude.ready()).thenReturn(true);
        when(gpt.respond(anyString(), anyString())).thenReturn("동일한 동작에서 입력 타입이 다를 때 오버로딩을 어떻게 사용하시겠습니까?");
        when(claude.respond(anyString(), anyString())).thenReturn("잘한 점: 입력 형태를 구별했습니다. 빠진 핵심: 반환 타입만 다른 것은 안 됩니다. 다음 연습: 예시를 작성하세요.");
        long id = start();
        mvc.perform(post("/api/v8/interviews/" + id + "/answer").contentType(MediaType.APPLICATION_JSON).content(ANSWER))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.feedback").isNotEmpty())
                .andExpect(jsonPath("$.sourceSnapshot").value(org.hamcrest.Matchers.containsString("[CARD:101]")));
        var order = inOrder(gpt, claude);
        order.verify(gpt).respond(anyString(), anyString());
        order.verify(claude).respond(anyString(), anyString());
        mvc.perform(post("/api/v8/interviews/" + id + "/answer").contentType(MediaType.APPLICATION_JSON).content(ANSWER))
                .andExpect(status().isConflict());
        verify(claude, times(1)).respond(anyString(), anyString());
        mvc.perform(get("/api/v8/interviews?limit=1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].status").value("COMPLETED"))
                .andExpect(jsonPath("$[0].answer").doesNotExist());
        mvc.perform(get("/api/v8/interviews/availability"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.remaining").value(2));
    }

    @Test
    void failedClaudeCallIsNotRepeatedAndGptFailureUsesDailyQuota() throws Exception {
        when(gpt.ready()).thenReturn(true);
        when(claude.ready()).thenReturn(true);
        when(gpt.respond(anyString(), anyString())).thenReturn("오버로딩의 사용 사례는 무엇인가요?")
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY, "GPT 오류"));
        when(claude.respond(anyString(), anyString())).thenThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Claude 오류"));
        long id = start();
        mvc.perform(post("/api/v8/interviews/" + id + "/answer").contentType(MediaType.APPLICATION_JSON).content(ANSWER))
                .andExpect(status().isBadGateway());
        mvc.perform(get("/api/v8/interviews/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"));
        mvc.perform(post("/api/v8/interviews/" + id + "/answer").contentType(MediaType.APPLICATION_JSON).content(ANSWER))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/v8/interviews").contentType(MediaType.APPLICATION_JSON).content(START))
                .andExpect(status().isBadGateway());
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM interview_requests", Integer.class));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM interview_sessions", Integer.class));
        verify(claude, times(1)).respond(anyString(), anyString());
    }

    @Test
    void quotaAndBadConceptDoNotSendDataToProviders() throws Exception {
        when(gpt.ready()).thenReturn(true);
        when(claude.ready()).thenReturn(true);
        mvc.perform(post("/api/v8/interviews").contentType(MediaType.APPLICATION_JSON)
                .content("{\"conceptId\":9999,\"consentToExternalAI\":true}"))
                .andExpect(status().isNotFound());
        for (int i = 0; i < 3; i++) jdbc.update("INSERT INTO interview_requests DEFAULT VALUES");
        mvc.perform(post("/api/v8/interviews").contentType(MediaType.APPLICATION_JSON).content(START))
                .andExpect(status().isTooManyRequests());
        verify(gpt, never()).respond(anyString(), anyString());
        mvc.perform(get("/api/v8/interviews?limit=30")).andExpect(status().isBadRequest());
    }

    @Test
    void strategyUsesEvidenceFromAttemptsGradingAndCompletedFocus() throws Exception {
        for (int i = 0; i < 4; i++) {
            jdbc.update("INSERT INTO attempts (question_id, selected_choice, is_correct) VALUES (101, 2, false)");
        }
        jdbc.update("INSERT INTO review_schedules (question_id, next_review_at) VALUES (101, DATEADD('DAY', -1, CURRENT_TIMESTAMP))");
        jdbc.update("""
                INSERT INTO code_submissions(challenge_id,language,source_code,passed_tests,total_tests,is_correct,feedback)
                VALUES (601,'JAVA','class Main {}',0,3,false,'retry')
                """);
        long now = Instant.now().toEpochMilli();
        jdbc.update("""
                INSERT INTO focus_sessions(goal,focus_minutes,break_minutes,state,started_at_ms,deadline_ms,completed_at_ms)
                VALUES ('복습',25,5,'COMPLETED',?,0,?)
                """, now - 2_000_000, now);
        mvc.perform(get("/api/v8/insights")).andExpect(status().isOk())
                .andExpect(jsonPath("$.topics[0].topicId").value(1))
                .andExpect(jsonPath("$.topics[0].action").value("REVIEW_DUE"))
                .andExpect(jsonPath("$.topics[0].recentAttempts").value(4))
                .andExpect(jsonPath("$.topics[0].recentCorrect").value(0))
                .andExpect(jsonPath("$.codeSubmissions").value(1))
                .andExpect(jsonPath("$.correctCodeSubmissions").value(0))
                .andExpect(jsonPath("$.plannedFocusMinutesLast7Days").value(25));
    }

    private long start() throws Exception {
        var result = mvc.perform(post("/api/v8/interviews").contentType(MediaType.APPLICATION_JSON).content(START))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("OPEN"))
                .andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }
}
