package com.example.studycoach;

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

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class DiagnosticControllerTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean com.example.studycoach.ai.OpenAiGateway gpt;
    @MockitoBean com.example.studycoach.ai.ClaudeGateway claude;
    @MockitoBean com.example.studycoach.ai.OllamaClient ollama;

    private JsonNode start() throws Exception {
        return mapper.readTree(mvc.perform(post("/api/diagnostics"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.completed").value(false))
                .andExpect(jsonPath("$.questions.length()").value(3))
                .andExpect(jsonPath("$.questions[0].correctChoice").doesNotExist())
                .andExpect(jsonPath("$.questions[0].explanation").doesNotExist())
                .andExpect(jsonPath("$.feedback.length()").value(0))
                .andReturn().getResponse().getContentAsString());
    }

    private String payload(JsonNode session, List<Integer> choices) throws Exception {
        var answers = new java.util.ArrayList<Map<String, Integer>>();
        for (int i = 0; i < 3; i++) answers.add(Map.of(
                "questionId", session.path("questions").get(i).path("questionId").asInt(),
                "choice", choices.get(i)));
        return mapper.writeValueAsString(Map.of("answers", answers));
    }

    @Test
    void startShowsOnlyThreeQuestionPromptsAndPersistsPendingSession() throws Exception {
        JsonNode session = start();
        long id = session.path("id").asLong();
        assertEquals(List.of(1, 2, 3), List.of(
                session.path("questions").get(0).path("topicId").asInt(),
                session.path("questions").get(1).path("topicId").asInt(),
                session.path("questions").get(2).path("topicId").asInt()));
        mvc.perform(get("/api/diagnostics/{id}", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.questions[1].correctChoice").doesNotExist())
                .andExpect(jsonPath("$.feedback.length()").value(0));
        assertEquals(3, jdbc.queryForObject(
                "SELECT COUNT(*) FROM diagnostic_items WHERE session_id = ?", Integer.class, id));
        verify(gpt, never()).respond(anyString(), anyString());
        verify(claude, never()).respond(anyString(), anyString());
        verify(ollama, never()).explain(anyString(), anyString());
    }

    @Test
    void gradesOnceReopensResultAndNeverChangesPracticeOrCallsAnyModel() throws Exception {
        JsonNode session = start();
        long id = session.path("id").asLong();
        mvc.perform(post("/api/diagnostics/{id}/submit", id).contentType(MediaType.APPLICATION_JSON)
                .content(payload(session, List.of(1, 1, 1))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.completed").value(true))
                .andExpect(jsonPath("$.correctCount").value(2))
                .andExpect(jsonPath("$.feedback.length()").value(3))
                .andExpect(jsonPath("$.feedback[0].correctChoice").value(1))
                .andExpect(jsonPath("$.feedback[2].correct").value(false));
        mvc.perform(get("/api/diagnostics/{id}", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.correctCount").value(2));
        mvc.perform(post("/api/diagnostics/{id}/submit", id).contentType(MediaType.APPLICATION_JSON)
                .content(payload(session, List.of(2, 2, 2))))
                .andExpect(status().isConflict());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM attempts", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM review_schedules", Integer.class));
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM diagnostic_sessions WHERE id=? AND completed_at IS NOT NULL", Integer.class, id));
        verify(gpt, never()).respond(anyString(), anyString());
        verify(claude, never()).respond(anyString(), anyString());
        verify(ollama, never()).explain(anyString(), anyString());
    }

    @Test
    void rejectsMissingDuplicateOrForeignAnswersWithoutPartialGrading() throws Exception {
        JsonNode session = start();
        long id = session.path("id").asLong();
        int first = session.path("questions").get(0).path("questionId").asInt();
        int second = session.path("questions").get(1).path("questionId").asInt();
        mvc.perform(post("/api/diagnostics/{id}/submit", id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"answers\":[{\"questionId\":"+first+",\"choice\":1}]}"))
                .andExpect(status().isBadRequest());
        String duplicate = mapper.writeValueAsString(Map.of("answers", List.of(
                Map.of("questionId", first, "choice", 1),
                Map.of("questionId", first, "choice", 2),
                Map.of("questionId", second, "choice", 1))));
        mvc.perform(post("/api/diagnostics/{id}/submit", id).contentType(MediaType.APPLICATION_JSON)
                .content(duplicate)).andExpect(status().isBadRequest());
        mvc.perform(post("/api/diagnostics/{id}/submit", id).contentType(MediaType.APPLICATION_JSON)
                .content(payload(session, List.of(5, 1, 1))))
                .andExpect(status().isBadRequest());
        String foreign = mapper.writeValueAsString(Map.of("answers", List.of(
                Map.of("questionId", first, "choice", 1),
                Map.of("questionId", second, "choice", 1),
                Map.of("questionId", 99999, "choice", 1))));
        mvc.perform(post("/api/diagnostics/{id}/submit", id).contentType(MediaType.APPLICATION_JSON)
                .content(foreign)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/diagnostics/{id}", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.completed").value(false))
                .andExpect(jsonPath("$.feedback.length()").value(0));
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM diagnostic_items WHERE session_id = ? AND selected_choice IS NOT NULL",
                Integer.class, id));
        mvc.perform(get("/api/diagnostics/999999999")).andExpect(status().isNotFound());
    }
}
