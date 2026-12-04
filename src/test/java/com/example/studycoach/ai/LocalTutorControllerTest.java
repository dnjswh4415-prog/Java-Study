package com.example.studycoach.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "coach.local-ai.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class LocalTutorControllerTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean OllamaClient ollama;
    @MockitoBean OpenAiGateway gpt;
    @MockitoBean ClaudeGateway claude;

    private long submit() throws Exception {
        String response = mvc.perform(post("/api/attempts").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionId\":101,\"choice\":2,\"reason\":\"반환 타입만 다르면 오버로딩일 것 같습니다\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.attemptId").isNumber())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response).path("attemptId").asLong();
    }

    @Test
    void requiresExistingSubmittedAttemptAndNeverRevealsAnswerForArbitraryQuestionId() throws Exception {
        when(ollama.ready()).thenReturn(true);
        mvc.perform(post("/api/local-ai/explanations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"attemptId\":999999,\"questionId\":101}"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/local-ai/explanations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"questionId\":101}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/local-ai/explanations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"attemptId\":0}"))
                .andExpect(status().isBadRequest());
        verify(ollama, never()).explain(anyString(), anyString());
    }

    @Test
    void generatesForSubmittedAttemptAndCachesWithoutCallingPaidProviders() throws Exception {
        when(ollama.ready()).thenReturn(true);
        when(ollama.model()).thenReturn("qwen3:8b");
        when(ollama.explain(anyString(), anyString())).thenReturn("반환 타입만으로는 오버로딩하지 않습니다.");
        long id = submit();
        String payload = "{\"attemptId\":" + id + "}";
        mvc.perform(get("/api/local-ai/availability"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.model").value("qwen3:8b"));
        mvc.perform(post("/api/local-ai/explanations").contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isOk()).andExpect(jsonPath("$.cached").value(false))
                .andExpect(jsonPath("$.basis").value("INTERNAL_CURATED_QUESTION"))
                .andExpect(jsonPath("$.explanation").isNotEmpty());
        mvc.perform(post("/api/local-ai/explanations").contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isOk()).andExpect(jsonPath("$.cached").value(true));
        verify(ollama, times(1)).explain(anyString(), org.mockito.ArgumentMatchers.contains("반환 타입만 다르면"));
        verify(gpt, never()).respond(anyString(), anyString());
        verify(claude, never()).respond(anyString(), anyString());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM local_ai_explanations WHERE attempt_id=?", Integer.class, id));
    }

    @Test
    void failureDoesNotStoreExplanationAndNeverFallsBack() throws Exception {
        when(ollama.ready()).thenReturn(true);
        when(ollama.explain(anyString(), anyString())).thenThrow(
                new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                        "로컬 연결 실패"));
        long id = submit();
        mvc.perform(post("/api/local-ai/explanations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"attemptId\":" + id + "}"))
                .andExpect(status().isServiceUnavailable());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM local_ai_explanations", Integer.class));
        verify(gpt, never()).respond(anyString(), anyString());
        verify(claude, never()).respond(anyString(), anyString());
    }
}
