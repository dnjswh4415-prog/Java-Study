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

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RecallControllerTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;

    private JsonNode postJson(String path, Object body) throws Exception {
        return json.readTree(mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }
    private long start(int question) throws Exception { return postJson("/api/recall/sessions", Map.of("questionId", question)).path("id").asLong(); }
    private void answer(long id) throws Exception { postJson("/api/recall/sessions/"+id+"/answer", Map.of("answer", "내가 기억해 쓴 설명 <script>alert(1)</script>")); }
    private JsonNode rate(long id, String rating) throws Exception { return postJson("/api/recall/sessions/"+id+"/assessment", Map.of("rating", rating)); }
    private void due(int question) { jdbc.update("UPDATE recall_review_schedules SET next_review_at=DATEADD('DAY',-1,CURRENT_TIMESTAMP) WHERE question_id=?", question); }
    private void daysNear(int question, int expected) {
        LocalDateTime next = jdbc.queryForObject("SELECT next_review_at FROM recall_review_schedules WHERE question_id=?", java.sql.Timestamp.class, question).toLocalDateTime();
        long seconds = ChronoUnit.SECONDS.between(LocalDateTime.now(), next);
        assertTrue(Math.abs(seconds - expected*86400L) < 10, "expected interval days: "+expected+", seconds: "+seconds);
    }

    @Test void twelveSeparatePromptsHaveMatchingConceptPracticeLinksAndDoNotChangeOldBank() throws Exception {
        mvc.perform(get("/api/recall/questions")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(12))
                .andExpect(jsonPath("$[0].referenceAnswer").doesNotExist()).andExpect(jsonPath("$[0].rubric").doesNotExist())
                .andExpect(jsonPath("$[0].options").doesNotExist());
        assertEquals(12, jdbc.queryForObject("""
                SELECT COUNT(*) FROM recall_questions q JOIN practice_concept_tags t
                  ON t.question_id=q.practice_question_id AND t.concept_key=q.concept_key
                  JOIN question_meta m ON m.question_id=t.question_id AND m.track='PRACTICE'
                  WHERE LENGTH(q.reference_answer)>20 AND LENGTH(q.rubric)>20
                """, Integer.class));
        assertEquals(20, jdbc.queryForObject("SELECT COUNT(*) FROM question_meta WHERE track='PRACTICE'", Integer.class));
        assertEquals(24, jdbc.queryForObject("SELECT COUNT(*) FROM question_meta WHERE track='DIAGNOSTIC'", Integer.class));
        assertEquals(3, jdbc.queryForObject("SELECT COUNT(DISTINCT topic_id) FROM recall_questions", Integer.class));
    }

    @Test void unansweredSessionsHideReferencesAndRepeatedStartsResumeUntilAssessment() throws Exception {
        long id = start(1001);
        assertEquals(id, start(1001));
        mvc.perform(get("/api/recall/sessions/{id}",id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN")).andExpect(jsonPath("$.feedback").doesNotExist())
                .andExpect(jsonPath("$.answer").doesNotExist());
        mvc.perform(get("/api/recall/sessions")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].referenceAnswer").doesNotExist()).andExpect(jsonPath("$[0].answer").doesNotExist());
        answer(id);
        assertEquals(id, start(1001));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM recall_sessions", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM recall_review_schedules", Integer.class));
        rate(id,"GOOD");
        assertNotEquals(id,start(1001));
    }

    @Test void submissionRevealsSnapshotButDoesNotInventCorrectnessOrObjectiveAttempts() throws Exception {
        long oldAttempts=jdbc.queryForObject("SELECT COUNT(*) FROM attempts",Long.class);
        long oldReviews=jdbc.queryForObject("SELECT COUNT(*) FROM review_schedules",Long.class);
        long id=start(1002);
        var before=jdbc.queryForMap("SELECT * FROM recall_sessions WHERE id=?",id);
        jdbc.update("UPDATE recall_questions SET prompt='future prompt',reference_answer='future ref',rubric='future rubric',version_label='v2',practice_question_id=106 WHERE id=1002");
        JsonNode result=postJson("/api/recall/sessions/"+id+"/answer",Map.of("answer","  false と true / 내 답  "));
        assertEquals("ANSWERED",result.path("status").asText());
        assertEquals("false と true / 내 답",result.path("answer").asText());
        assertEquals(before.get("PROMPT_SNAPSHOT"),result.path("prompt").asText());
        assertEquals(before.get("REFERENCE_SNAPSHOT"),result.path("feedback").path("referenceAnswer").asText());
        assertEquals(before.get("RUBRIC_SNAPSHOT"),result.path("feedback").path("rubric").asText());
        assertEquals("SELF",result.path("feedback").path("assessmentType").asText());
        assertEquals(107,result.path("feedback").path("practiceQuestionId").asInt());
        assertFalse(result.has("correct")); assertFalse(result.has("score"));
        assertEquals(oldAttempts,jdbc.queryForObject("SELECT COUNT(*) FROM attempts",Long.class));
        assertEquals(oldReviews,jdbc.queryForObject("SELECT COUNT(*) FROM review_schedules",Long.class));
        mvc.perform(post("/api/recall/sessions/{id}/answer",id).contentType(MediaType.APPLICATION_JSON).content("{\"answer\":\"overwrite\"}"))
                .andExpect(status().isConflict());
        assertEquals("false と true / 내 답",jdbc.queryForObject("SELECT answer FROM recall_sessions WHERE id=?",String.class,id));
    }

    @Test void validationAndStateTransitionsRejectMissingOversizeAndUnknownValues() throws Exception {
        mvc.perform(post("/api/recall/sessions").contentType(MediaType.APPLICATION_JSON).content("{}" )).andExpect(status().isBadRequest());
        mvc.perform(post("/api/recall/sessions").contentType(MediaType.APPLICATION_JSON).content("{\"questionId\":111}" )).andExpect(status().isNotFound());
        mvc.perform(get("/api/recall/sessions/-1")).andExpect(status().isNotFound());
        long id=start(1001);
        for(String body:new String[]{"{}","{\"answer\":null}","{\"answer\":\"   \"}"})
            mvc.perform(post("/api/recall/sessions/{id}/answer",id).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        mvc.perform(post("/api/recall/sessions/{id}/answer",id).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("answer","x".repeat(3001))))).andExpect(status().isBadRequest());
        mvc.perform(post("/api/recall/sessions/{id}/assessment",id).contentType(MediaType.APPLICATION_JSON).content("{\"rating\":\"GOOD\"}"))
                .andExpect(status().isConflict());
        answer(id);
        for(String body:new String[]{"{}","{\"rating\":\"PASS\"}"})
            mvc.perform(post("/api/recall/sessions/{id}/assessment",id).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        for(int limit:new int[]{0,51}) mvc.perform(get("/api/recall/sessions?limit="+limit)).andExpect(status().isBadRequest());
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM recall_review_schedules",Integer.class));
    }

    @Test void selfRatingsUseSeparateScheduleAndAreOneShotWithStableHistoricalDates() throws Exception {
        long again=start(1001); answer(again); rate(again,"AGAIN"); daysNear(1001,1);
        long hard=start(2001); answer(hard); rate(hard,"HARD"); daysNear(2001,2);
        long good=start(3001); answer(good); JsonNode original=rate(good,"GOOD"); daysNear(3001,2);
        mvc.perform(post("/api/recall/sessions/{id}/assessment",good).contentType(MediaType.APPLICATION_JSON).content("{\"rating\":\"AGAIN\"}"))
                .andExpect(status().isConflict());
        for(int interval:new int[]{5,14,14}) {due(3001); long next=start(3001); answer(next); rate(next,"GOOD"); daysNear(3001,interval);}
        var reopened=json.readTree(mvc.perform(get("/api/recall/sessions/{id}",good)).andReturn().getResponse().getContentAsString());
        assertEquals(original.path("nextReviewAt"),reopened.path("nextReviewAt"));
        assertEquals(3,jdbc.queryForObject("SELECT streak FROM recall_review_schedules WHERE question_id=3001",Integer.class));
    }

    @Test void earlyPracticeCannotInflateStreakOrPostponeReviewAndAgainCanOnlyShorten() throws Exception {
        long first=start(1001); answer(first); rate(first,"GOOD");
        var old=jdbc.queryForMap("SELECT * FROM recall_review_schedules WHERE question_id=1001");
        for(String rating:new String[]{"GOOD","HARD"}) {
            long early=start(1001); answer(early);
            assertFalse(rate(early,rating).path("scheduleChanged").asBoolean());
            assertEquals(old,jdbc.queryForMap("SELECT * FROM recall_review_schedules WHERE question_id=1001"));
        }
        long failed=start(1001); answer(failed); rate(failed,"AGAIN"); daysNear(1001,1);
        assertEquals(0,jdbc.queryForObject("SELECT streak FROM recall_review_schedules WHERE question_id=1001",Integer.class));
        // If the existing date is even sooner than one day, failure must not postpone it.
        jdbc.update("UPDATE recall_review_schedules SET next_review_at=DATEADD('HOUR',2,CURRENT_TIMESTAMP) WHERE question_id=1001");
        var sooner=jdbc.queryForObject("SELECT next_review_at FROM recall_review_schedules WHERE question_id=1001",java.sql.Timestamp.class);
        long early=start(1001); answer(early); rate(early,"AGAIN");
        assertEquals(sooner,jdbc.queryForObject("SELECT next_review_at FROM recall_review_schedules WHERE question_id=1001",java.sql.Timestamp.class));
    }

    @Test void dueReviewsSortBeforeNewAndFutureReviews() throws Exception {
        for(int q:new int[]{1001,2001,3001}) {long id=start(q);answer(id);rate(id,"GOOD");}
        jdbc.update("UPDATE recall_review_schedules SET next_review_at=DATEADD('DAY',-2,CURRENT_TIMESTAMP) WHERE question_id=3001");
        due(2001);
        mvc.perform(get("/api/recall/questions")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(3001)).andExpect(jsonPath("$[0].category").value("REVIEW"))
                .andExpect(jsonPath("$[1].id").value(2001)).andExpect(jsonPath("$[2].category").value("NEW"))
                .andExpect(jsonPath("$[11].id").value(1001)).andExpect(jsonPath("$[11].category").value("EARLY"));
    }
}
