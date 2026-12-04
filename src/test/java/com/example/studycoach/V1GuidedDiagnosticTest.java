package com.example.studycoach;

import com.example.studycoach.ai.ClaudeGateway;
import com.example.studycoach.ai.OllamaClient;
import com.example.studycoach.ai.OpenAiGateway;
import com.fasterxml.jackson.databind.JsonNode;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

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

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class V1GuidedDiagnosticTest {
    private static final Map<Integer,Integer> KEYS = Map.ofEntries(
            Map.entry(111,2), Map.entry(112,3), Map.entry(113,2), Map.entry(114,4),
            Map.entry(211,3), Map.entry(212,2), Map.entry(213,2), Map.entry(214,3),
            Map.entry(311,1), Map.entry(312,2), Map.entry(313,1), Map.entry(314,4));
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean OllamaClient ollama;
    @MockitoBean OpenAiGateway gpt;
    @MockitoBean ClaudeGateway claude;

    private JsonNode start() throws Exception {
        return json.readTree(mvc.perform(post("/api/diagnostics"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.feedback.length()").value(0))
                .andExpect(jsonPath("$.questions[0].correctChoice").doesNotExist())
                .andReturn().getResponse().getContentAsString());
    }

    private JsonNode submit(JsonNode session, boolean wrongJava) throws Exception {
        List<Map<String,Integer>> answers = new ArrayList<>();
        for (JsonNode q : session.path("questions")) {
            int id = q.path("questionId").asInt();
            int choice = wrongJava && q.path("topicId").asInt() == 1 ? 1 : KEYS.get(id);
            answers.add(Map.of("questionId", id, "choice", choice));
        }
        String response = mvc.perform(post("/api/diagnostics/{id}/submit", session.path("id").asLong())
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("answers", answers))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readTree(response);
    }

    @Test void firstFourConceptsRotateAndCuratedLinksPointToPractice() throws Exception {
        var javaQuestions = new java.util.HashSet<Integer>();
        for (int i = 0; i < 4; i++) javaQuestions.add(start().path("questions").get(0).path("questionId").asInt());
        assertEquals(Set.of(111,112,113,114), javaQuestions);
        assertEquals(24, jdbc.queryForObject("SELECT COUNT(*) FROM question_meta WHERE track='DIAGNOSTIC'", Integer.class));
        assertEquals(24, jdbc.queryForObject("SELECT COUNT(*) FROM diagnostic_practice_links", Integer.class));
        assertEquals(0, jdbc.queryForObject("""
                SELECT COUNT(*) FROM diagnostic_practice_links l
                LEFT JOIN question_meta diagnostic ON diagnostic.question_id=l.diagnostic_question_id
                LEFT JOIN question_meta practice ON practice.question_id=l.practice_question_id
                WHERE diagnostic.track <> 'DIAGNOSTIC' OR practice.track <> 'PRACTICE'
                   OR diagnostic.track IS NULL OR practice.track IS NULL
                """, Integer.class));
        assertEquals(106, jdbc.queryForObject("SELECT practice_question_id FROM diagnostic_practice_links WHERE diagnostic_question_id=111", Integer.class));
    }

    @Test void unfinishedAndDisabledGuidanceFailClosedWithoutPaidModels() throws Exception {
        JsonNode pending = start();
        long id = pending.path("id").asLong();
        mvc.perform(post("/api/diagnostics/{id}/ai-guide", id)).andExpect(status().isConflict());
        submit(pending, true);
        mvc.perform(post("/api/diagnostics/{id}/ai-guide", id))
                .andExpect(status().isServiceUnavailable());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM diagnostic_ai_guides WHERE session_id=?", Integer.class, id));
        verify(ollama, never()).explain(anyString(), anyString());
        verify(gpt, never()).respond(anyString(), anyString());
        verify(claude, never()).respond(anyString(), anyString());
        mvc.perform(post("/api/diagnostics/99999999/ai-guide")).andExpect(status().isNotFound());
    }

    @Test void optInGuideUsesOnlyLocalDataAndCachesWithoutChangingScores() throws Exception {
        JsonNode pending = start();
        JsonNode result = submit(pending, true);
        long id = result.path("id").asLong();
        assertEquals(2, result.path("correctCount").asInt());
        when(ollama.ready()).thenReturn(true);
        when(ollama.model()).thenReturn("qwen3:4b");
        when(ollama.explain(anyString(), anyString())).thenReturn("Java 개념을 복습하고 관련 문제를 풀어 보세요.");
        mvc.perform(post("/api/diagnostics/{id}/ai-guide", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cached").value(false))
                .andExpect(jsonPath("$.basis").value("INTERNAL_DIAGNOSTIC"));
        mvc.perform(post("/api/diagnostics/{id}/ai-guide", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cached").value(true))
                .andExpect(jsonPath("$.guidance").value("Java 개념을 복습하고 관련 문제를 풀어 보세요."));
        verify(ollama, times(1)).explain(anyString(), anyString());
        verify(gpt, never()).respond(anyString(), anyString());
        verify(claude, never()).respond(anyString(), anyString());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM diagnostic_ai_guides WHERE session_id=?", Integer.class, id));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM attempts", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM review_schedules", Integer.class));
        mvc.perform(get("/api/diagnostics/{id}", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.correctCount").value(2));
    }

    @Test void diagnosticWrongTopicPrioritizesUnseenButNeverDisplacesDueReview() throws Exception {
        JsonNode pending = start();
        submit(pending, true);
        mvc.perform(get("/api/study-plan?limit=3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].topicId").value(1))
                .andExpect(jsonPath("$.items[0].why").value(org.hamcrest.Matchers.containsString("참고 신호")));
        mvc.perform(post("/api/attempts").contentType(MediaType.APPLICATION_JSON)
                .content("{\"questionId\":201,\"choice\":1}"))
                .andExpect(status().isCreated());
        jdbc.update("UPDATE review_schedules SET next_review_at=DATEADD('DAY', -1, CURRENT_TIMESTAMP) WHERE question_id=201");
        mvc.perform(get("/api/study-plan?limit=1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].questionId").value(201))
                .andExpect(jsonPath("$.items[0].category").value("REVIEW"));
    }
}
