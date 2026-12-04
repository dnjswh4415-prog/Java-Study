package com.example.studycoach.official;

import com.example.studycoach.ai.ClaudeGateway;
import com.example.studycoach.ai.OllamaClient;
import com.example.studycoach.ai.OpenAiGateway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OfficialEvidenceControllerTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean OllamaClient ollama;
    @MockitoBean OpenAiGateway gpt;
    @MockitoBean ClaudeGateway claude;

    @Test void readOnlySearchReturnsProvenanceWithoutModelCallsOrLearningWrites() throws Exception {
        var sessions = jdbc.queryForList("SELECT * FROM recall_sessions ORDER BY id");
        var reviews = jdbc.queryForList("SELECT * FROM recall_review_schedules ORDER BY question_id");
        var attempts = jdbc.queryForList("SELECT * FROM attempts ORDER BY id");
        mvc.perform(get("/api/v3/evidence/catalog")).andExpect(status().isOk())
                .andExpect(jsonPath("$.sources.length()").value(8)).andExpect(jsonPath("$.excerptCount").value(12));
        mvc.perform(get("/api/v3/evidence/search").param("query", "List.copyOf"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].excerptId").value("JAVA21-LIST-P1"))
                .andExpect(jsonPath("$.items[0].documentVersion").value("Java SE 21"))
                .andExpect(jsonPath("$.items[0].textSha256").isNotEmpty())
                .andExpect(jsonPath("$.items[0].quote").isNotEmpty()).andExpect(jsonPath("$.answerGenerated").value(false));
        mvc.perform(get("/api/v3/evidence/search").param("query", "우주선"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(0));
        org.junit.jupiter.api.Assertions.assertEquals(sessions, jdbc.queryForList("SELECT * FROM recall_sessions ORDER BY id"));
        org.junit.jupiter.api.Assertions.assertEquals(reviews, jdbc.queryForList("SELECT * FROM recall_review_schedules ORDER BY question_id"));
        org.junit.jupiter.api.Assertions.assertEquals(attempts, jdbc.queryForList("SELECT * FROM attempts ORDER BY id"));
        verifyNoInteractions(ollama, gpt, claude);
    }
    @Test void requestValidationAndNoGenerationEndpoint() throws Exception {
        mvc.perform(get("/api/v3/evidence/search")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v3/evidence/search").param("query", " ")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v3/evidence/search").param("query", "인덱스").param("sourceId", "bad")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v3/evidence/search").param("query", "인덱스").param("limit", "11")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/v3/evidence/search")).andExpect(status().isMethodNotAllowed());
        mvc.perform(get("/official-evidence.html")).andExpect(status().isOk());
        verifyNoInteractions(ollama, gpt, claude);
    }
}
