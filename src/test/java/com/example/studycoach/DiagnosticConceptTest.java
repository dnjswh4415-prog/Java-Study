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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class DiagnosticConceptTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;

    private JsonNode start() throws Exception {
        return json.readTree(mvc.perform(post("/api/diagnostics"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.feedback.length()").value(0))
                .andExpect(jsonPath("$.questions[0].conceptKey").doesNotExist())
                .andExpect(jsonPath("$.questions[0].correctChoice").doesNotExist())
                .andReturn().getResponse().getContentAsString());
    }

    @Test void eachTopicCoversFourConceptsBeforeRepeatingAndSavesSnapshots() throws Exception {
        List<Set<String>> seen = List.of(new HashSet<>(), new HashSet<>(), new HashSet<>());
        for (int i = 0; i < 4; i++) {
            JsonNode session = start();
            for (int j = 0; j < 3; j++) {
                long id = session.path("questions").get(j).path("questionId").asLong();
                String key = jdbc.queryForObject("""
                        SELECT concept_key FROM diagnostic_item_concepts
                         WHERE session_id=? AND question_id=?
                        """, String.class, session.path("id").asLong(), id);
                assertTrue(seen.get(j).add(key), "An exposed concept repeated before all four were seen");
            }
        }
        for (Set<String> topic : seen) assertEquals(4, topic.size());
        assertEquals(12, jdbc.queryForObject("SELECT COUNT(*) FROM diagnostic_item_concepts", Integer.class));
    }

    @Test void resultShowsFrozenConceptAndOnlyItsLinkedUnseenPracticeGetsPriority() throws Exception {
        JsonNode session = start();
        JsonNode javaQuestion = session.path("questions").get(0);
        long qid = javaQuestion.path("questionId").asLong();
        long practiceId = jdbc.queryForObject("""
                SELECT practice_question_id FROM diagnostic_practice_links
                 WHERE diagnostic_question_id=?
                """, Long.class, qid);
        String label = jdbc.queryForObject("""
                SELECT concept_title FROM diagnostic_item_concepts
                 WHERE session_id=? AND question_id=?
                """, String.class, session.path("id").asLong(), qid);
        List<Map<String, Long>> answers = new ArrayList<>();
        for (JsonNode q : session.path("questions")) {
            long questionId = q.path("questionId").asLong();
            int correct = jdbc.queryForObject("""
                    SELECT correct_choice_snapshot FROM diagnostic_items
                     WHERE session_id=? AND question_id=?
                    """, Integer.class, session.path("id").asLong(), questionId);
            int choice = questionId == qid ? correct % 4 + 1 : correct;
            answers.add(Map.of("questionId", questionId, "choice", (long) choice));
        }
        String payload = json.writeValueAsString(Map.of("answers", answers));
        mvc.perform(post("/api/diagnostics/{id}/submit", session.path("id").asLong())
                .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.feedback[0].conceptTitle").value(label))
                .andExpect(jsonPath("$.feedback[0].correct").value(false));
        mvc.perform(get("/api/diagnostics/{id}", session.path("id").asLong()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.feedback[0].conceptTitle").value(label));
        start(); // An unfinished newer diagnostic cannot replace the latest completed feedback.
        mvc.perform(get("/api/study-plan?limit=3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].questionId").value((int) practiceId))
                .andExpect(jsonPath("$.items[0].why").value(org.hamcrest.Matchers.containsString(label)));
        mvc.perform(post("/api/attempts").contentType(MediaType.APPLICATION_JSON)
                .content("{\"questionId\":201,\"choice\":1}"))
                .andExpect(status().isCreated());
        jdbc.update("UPDATE review_schedules SET next_review_at=DATEADD('DAY', -1, CURRENT_TIMESTAMP) WHERE question_id=201");
        mvc.perform(get("/api/study-plan?limit=1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].questionId").value(201))
                .andExpect(jsonPath("$.items[0].category").value("REVIEW"));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM attempts WHERE question_id=?", Integer.class, qid));
        assertFalse(label.isBlank());
    }

    @Test void missingTagFailsClosedWithoutCreatingPartialSession() throws Exception {
        int before = jdbc.queryForObject("SELECT COUNT(*) FROM diagnostic_sessions", Integer.class);
        jdbc.update("DELETE FROM diagnostic_concept_tags WHERE question_id=111");
        mvc.perform(post("/api/diagnostics")).andExpect(status().isServiceUnavailable());
        assertEquals(before, jdbc.queryForObject("SELECT COUNT(*) FROM diagnostic_sessions", Integer.class));
    }
}
