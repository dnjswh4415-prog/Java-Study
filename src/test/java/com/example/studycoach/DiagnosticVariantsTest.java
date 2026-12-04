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

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class DiagnosticVariantsTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;

    private JsonNode start() throws Exception {
        return json.readTree(mvc.perform(post("/api/diagnostics"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.feedback.length()").value(0))
                .andExpect(jsonPath("$.questions[0].conceptKey").doesNotExist())
                .andExpect(jsonPath("$.questions[0].priorExposureCount").doesNotExist())
                .andExpect(jsonPath("$.questions[0].correctChoice").doesNotExist())
                .andReturn().getResponse().getContentAsString());
    }

    private JsonNode submit(JsonNode session) throws Exception {
        var answers = new ArrayList<Map<String, Long>>();
        for (JsonNode q : session.path("questions"))
            answers.add(Map.of("questionId", q.path("questionId").asLong(), "choice", 1L));
        return json.readTree(mvc.perform(post("/api/diagnostics/{id}/submit", session.path("id").asLong())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("answers", answers))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    @Test void eachConceptHasTwoDifferentPromptsWithCompleteHoldoutLinks() {
        assertEquals(List.of(2,2,2,2,2,2,2,2,2,2,2,2), jdbc.queryForList("""
                SELECT COUNT(*) FROM diagnostic_concept_tags t
                JOIN question_meta m ON m.question_id=t.question_id WHERE m.track='DIAGNOSTIC'
                GROUP BY t.concept_key ORDER BY t.concept_key
                """, Integer.class));
        assertEquals(24, jdbc.queryForObject("SELECT COUNT(DISTINCT prompt) FROM questions q JOIN question_meta m ON m.question_id=q.id WHERE m.track='DIAGNOSTIC'", Integer.class));
        assertEquals(24, jdbc.queryForObject("SELECT COUNT(*) FROM diagnostic_practice_links", Integer.class));
        assertEquals(0, jdbc.queryForObject("""
                SELECT COUNT(*) FROM diagnostic_practice_links l
                JOIN questions dq ON dq.id=l.diagnostic_question_id
                JOIN questions pq ON pq.id=l.practice_question_id
                JOIN question_meta pm ON pm.question_id=pq.id
                WHERE pm.track<>'PRACTICE' OR dq.topic_id<>pq.topic_id
                """, Integer.class));
    }

    @Test void eightStartsUseAllVariantsBeforeRepeatingEvenWhenNotSubmitted() throws Exception {
        List<Set<Long>> seen = List.of(new HashSet<>(), new HashSet<>(), new HashSet<>());
        List<Set<String>> concepts = List.of(new HashSet<>(), new HashSet<>(), new HashSet<>());
        JsonNode first = null;
        for (int round = 0; round < 8; round++) {
            JsonNode session = start();
            if (round == 0) first = submit(session);
            for (int topic = 0; topic < 3; topic++) {
                long qid = session.path("questions").get(topic).path("questionId").asLong();
                assertTrue(seen.get(topic).add(qid), "question repeated before both variants were exposed");
                if (round < 4) assertTrue(concepts.get(topic).add(jdbc.queryForObject("SELECT concept_key FROM diagnostic_concept_tags WHERE question_id=?", String.class, qid)));
                assertEquals(0L, jdbc.queryForObject("SELECT prior_exposure_count FROM diagnostic_items WHERE session_id=? AND question_id=?", Long.class, session.path("id").asLong(), qid));
            }
        }
        JsonNode repeated = submit(start());
        for (JsonNode feedback : repeated.path("feedback")) assertEquals(1, feedback.path("priorExposureCount").asInt());
        JsonNode historical = json.readTree(mvc.perform(get("/api/diagnostics/{id}", first.path("id").asLong()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals(first, historical, "later exposure must not rewrite an old session snapshot");
        for (JsonNode feedback : historical.path("feedback")) assertEquals(0, feedback.path("priorExposureCount").asInt());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM attempts", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM review_schedules", Integer.class));
    }

    @Test void existingUnevenHistoryUsesUnseenVariantOfLeastExposedConcept() throws Exception {
        // Simulate an old install: only the original questions have appeared, unevenly.
        for (int round = 0; round < 3; round++) {
            jdbc.update("INSERT INTO diagnostic_sessions DEFAULT VALUES");
            long sid = jdbc.queryForObject("SELECT MAX(id) FROM diagnostic_sessions", Long.class);
            for (int topic = 1; topic <= 3; topic++) {
                int qid = topic * 100 + 11 + round;
                jdbc.update("INSERT INTO diagnostic_items(session_id,question_id,display_order,correct_choice_snapshot,explanation_snapshot) VALUES (?,?,?,1,'legacy')", sid, qid, topic);
                jdbc.update("INSERT INTO diagnostic_item_concepts SELECT ?, question_id, concept_key, concept_title FROM diagnostic_concept_tags WHERE question_id=?", sid, qid);
            }
        }
        JsonNode session = start();
        assertEquals(114, session.path("questions").get(0).path("questionId").asInt());
        session = start();
        // Concepts now each have one exposure: the oldest concept gets its unseen variant.
        assertEquals(115, session.path("questions").get(0).path("questionId").asInt());
        assertEquals(215, session.path("questions").get(1).path("questionId").asInt());
        assertEquals(315, session.path("questions").get(2).path("questionId").asInt());
    }

    @Test void newHoldoutsNeverLeakThroughPracticeEndpoints() throws Exception {
        for (int qid : List.of(115,116,117,118,215,216,217,218,315,316,317,318)) {
            mvc.perform(get("/api/questions/{id}", qid)).andExpect(status().isNotFound());
            mvc.perform(post("/api/attempts").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"questionId\":" + qid + ",\"choice\":1}"))
                    .andExpect(status().isNotFound());
        }
        mvc.perform(get("/api/study-plan?limit=20"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalAvailable").value(15));
    }
}
