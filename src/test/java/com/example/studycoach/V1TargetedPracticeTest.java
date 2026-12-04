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
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class V1TargetedPracticeTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;

    private JsonNode start() throws Exception {
        return json.readTree(mvc.perform(post("/api/diagnostics")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.feedback.length()").value(0))
                .andExpect(jsonPath("$.questions[0].practiceQuestionId").doesNotExist())
                .andReturn().getResponse().getContentAsString());
    }

    private JsonNode submit(JsonNode session) throws Exception {
        var answers = new ArrayList<Map<String, Long>>();
        for (JsonNode q : session.path("questions")) answers.add(Map.of("questionId", q.path("questionId").asLong(), "choice", 1L));
        return json.readTree(mvc.perform(post("/api/diagnostics/{id}/submit", session.path("id").asLong())
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("answers", answers))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    @Test void allTwentyFourDiagnosticLinksHaveExplicitMatchingPracticeConcepts() {
        assertEquals(24, jdbc.queryForObject("""
                SELECT COUNT(*) FROM diagnostic_concept_tags d
                JOIN diagnostic_practice_links l ON l.diagnostic_question_id=d.question_id
                JOIN practice_concept_tags p ON p.question_id=l.practice_question_id AND p.concept_key=d.concept_key
                JOIN question_meta m ON m.question_id=p.question_id AND m.track='PRACTICE'
                """, Integer.class));
        assertEquals(List.of(106,107,206,306,307), jdbc.queryForList("""
                SELECT DISTINCT practice_question_id FROM diagnostic_practice_links
                WHERE diagnostic_question_id IN (111,112,211,311,313) ORDER BY practice_question_id
                """, Integer.class));
        assertEquals(20, jdbc.queryForObject("SELECT COUNT(*) FROM question_meta WHERE track='PRACTICE'", Integer.class));
    }

    @Test void fiveNewExercisesHideAnswersAndSaveReasonsReviewsAndCards() throws Exception {
        Map<Integer,Integer> keys = Map.of(106,2,107,4,206,3,306,1,307,4);
        for (var entry : keys.entrySet()) {
            mvc.perform(get("/api/questions/{id}", entry.getKey())).andExpect(status().isOk())
                    .andExpect(jsonPath("$.correctChoice").doesNotExist()).andExpect(jsonPath("$.explanation").doesNotExist());
            mvc.perform(get("/api/concepts/{id}", entry.getKey())).andExpect(status().isOk())
                    .andExpect(jsonPath("$.practiceQuestionId").value(entry.getKey()));
            mvc.perform(post("/api/attempts").contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(Map.of("questionId", entry.getKey(), "choice", entry.getValue(), "reason", "개념을 직접 설명했습니다"))))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.correct").value(true));
        }
        assertEquals(5, jdbc.queryForObject("SELECT COUNT(*) FROM attempts WHERE learner_reason='개념을 직접 설명했습니다'", Integer.class));
        assertEquals(5, jdbc.queryForObject("SELECT COUNT(*) FROM review_schedules", Integer.class));
    }

    @Test void wrongResourceQuestionRecommendsItsSpecificPracticeButDueReviewStillWins() throws Exception {
        JsonNode result = submit(start());
        assertEquals(106, result.path("feedback").get(0).path("practiceQuestionId").asInt());
        mvc.perform(get("/api/study-plan?limit=1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].questionId").value(106));
        mvc.perform(post("/api/attempts").contentType(MediaType.APPLICATION_JSON).content("{\"questionId\":201,\"choice\":1}"))
                .andExpect(status().isCreated());
        jdbc.update("UPDATE review_schedules SET next_review_at=DATEADD('DAY',-1,CURRENT_TIMESTAMP) WHERE question_id=201");
        mvc.perform(get("/api/study-plan?limit=1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].questionId").value(201)).andExpect(jsonPath("$.items[0].category").value("REVIEW"));
    }

    @Test void savedLinkAndPlanDoNotChangeWhenTheLiveMappingIsEdited() throws Exception {
        JsonNode result = submit(start());
        long sid = result.path("id").asLong();
        jdbc.update("UPDATE diagnostic_practice_links SET practice_question_id=104 WHERE diagnostic_question_id=111");
        JsonNode reopened = json.readTree(mvc.perform(get("/api/diagnostics/{id}", sid)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertEquals(result, reopened);
        assertEquals("SESSION_START", jdbc.queryForObject("SELECT snapshot_basis FROM diagnostic_item_practice_links WHERE session_id=? AND question_id=111", String.class, sid));
        mvc.perform(get("/api/study-plan?limit=1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].questionId").value(106));
    }

    @Test void missingOrWrongConceptLinkFailsBeforeCreatingAnySession() throws Exception {
        int before = jdbc.queryForObject("SELECT COUNT(*) FROM diagnostic_sessions", Integer.class);
        jdbc.update("UPDATE diagnostic_practice_links SET practice_question_id=104 WHERE diagnostic_question_id=111");
        mvc.perform(post("/api/diagnostics")).andExpect(status().isServiceUnavailable());
        assertEquals(before, jdbc.queryForObject("SELECT COUNT(*) FROM diagnostic_sessions", Integer.class));
        jdbc.update("UPDATE diagnostic_practice_links SET practice_question_id=106 WHERE diagnostic_question_id=111");
        jdbc.update("DELETE FROM practice_concept_tags WHERE question_id=106");
        mvc.perform(post("/api/diagnostics")).andExpect(status().isServiceUnavailable());
        assertEquals(before, jdbc.queryForObject("SELECT COUNT(*) FROM diagnostic_sessions", Integer.class));
    }
}
