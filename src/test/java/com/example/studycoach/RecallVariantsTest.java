package com.example.studycoach;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class RecallVariantsTest {
    @Autowired RecallService service;
    @Autowired JdbcTemplate jdbc;
    private void finish(long id) { service.submit(id,"내가 기억해 쓴 설명"); service.assess(id,RecallService.Rating.GOOD); }

    @Test void twentyFourPromptsBelongToTwelveGroupsWithExistingObjectiveBanksUnchanged() {
        assertEquals(12,service.questions().size());
        assertEquals(24,service.questions().stream().mapToInt(RecallService.Question::variantCount).sum());
        assertEquals(12,jdbc.queryForObject("SELECT COUNT(*) FROM recall_question_variants WHERE difficulty='APPLICATION'",Integer.class));
        assertEquals(20,jdbc.queryForObject("SELECT COUNT(*) FROM question_meta WHERE track='PRACTICE'",Integer.class));
        assertEquals(24,jdbc.queryForObject("SELECT COUNT(*) FROM question_meta WHERE track='DIAGNOSTIC'",Integer.class));
    }

    @ParameterizedTest
    @ValueSource(longs = {1001,1002,1003,1004,2001,2002,2003,2004,3001,3002,3003,3004})
    void everyConceptHasTwoDistinctPromptsAndSharesOneEarlyReviewSchedule(long questionId) {
        jdbc.update("DELETE FROM recall_sessions WHERE question_id=?",questionId);
        jdbc.update("DELETE FROM recall_review_schedules WHERE question_id=?",questionId);
        var question=service.questions().stream().filter(q->q.id()==questionId).findFirst().orElseThrow();
        assertEquals(2,question.variantCount());
        var base=service.start(questionId);
        assertEquals("BASE",base.variantKey());
        assertEquals(0L,base.previousExposures());
        assertNull(base.feedback());
        assertEquals(base.id(),service.start(questionId).id());
        finish(base.id());
        var schedule=jdbc.queryForMap("SELECT * FROM recall_review_schedules WHERE question_id=?",questionId);
        var variant=service.start(questionId);
        assertEquals("APPLY_01",variant.variantKey());
        assertEquals("APPLICATION",variant.difficulty());
        assertEquals(0L,variant.previousExposures());
        assertNotEquals(base.prompt(),variant.prompt());
        assertNull(variant.feedback());
        var answered=service.submit(variant.id(),"내가 쓴 적용 상황 설명");
        assertFalse(answered.feedback().referenceAnswer().isBlank());
        assertFalse(answered.feedback().rubric().isBlank());
        assertEquals(jdbc.queryForObject("SELECT practice_question_id FROM recall_questions WHERE id=?",Long.class,questionId).longValue(),answered.feedback().practiceQuestionId());
        assertFalse(service.assess(variant.id(),RecallService.Rating.GOOD).scheduleChanged());
        assertEquals(schedule,jdbc.queryForMap("SELECT * FROM recall_review_schedules WHERE question_id=?",questionId));
        assertEquals(1L,service.start(questionId).previousExposures());
    }

    @Test void allGroupsKeepSameConceptPracticeLinks() {
        assertEquals(12,jdbc.queryForObject("SELECT COUNT(*) FROM recall_questions q JOIN practice_concept_tags t ON t.question_id=q.practice_question_id WHERE t.concept_key=q.concept_key",Integer.class));
    }

    @Test void leastExposedVariantIsChosenWithoutResumingOrEarlyPracticeInflatingSchedules() {
        var base=service.start(1001);
        assertEquals("BASE",base.variantKey()); assertEquals("FOUNDATION",base.difficulty());
        assertEquals(0L,base.previousExposures()); assertNull(base.feedback());
        assertEquals(base.id(),service.start(1001).id());
        finish(base.id());
        var schedule=jdbc.queryForMap("SELECT * FROM recall_review_schedules WHERE question_id=1001");
        var apply=service.start(1001);
        assertEquals("APPLY_01",apply.variantKey()); assertEquals("APPLICATION",apply.difficulty());
        assertEquals(0L,apply.previousExposures()); assertNotEquals(base.prompt(),apply.prompt());
        assertNull(apply.feedback()); assertEquals(apply.id(),service.start(1001).id());
        finish(apply.id());
        assertEquals(schedule,jdbc.queryForMap("SELECT * FROM recall_review_schedules WHERE question_id=1001"));
        var again=service.start(1001);
        assertEquals("BASE",again.variantKey()); assertEquals(1L,again.previousExposures());
        assertEquals(0L,service.get(base.id()).previousExposures());
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM recall_review_schedules WHERE question_id=1001",Integer.class));
    }

    @Test void variantContentAndExposureSnapshotsSurviveLaterEditorialUpdates() {
        int oldAttempts=jdbc.queryForObject("SELECT COUNT(*) FROM attempts",Integer.class);
        finish(service.start(3001).id());
        var saved=service.start(3001);
        jdbc.update("UPDATE recall_question_variants SET prompt='future',reference_answer='future answer',rubric='future rubric',difficulty='FOUNDATION' WHERE question_id=3001");
        var answered=service.submit(saved.id(),"내 LEFT JOIN 설명");
        assertEquals(saved.prompt(),answered.prompt());
        assertEquals("APPLICATION",answered.difficulty());
        assertNotEquals("future answer",answered.feedback().referenceAnswer());
        assertEquals(306,answered.feedback().practiceQuestionId());
        assertEquals(saved.previousExposures(),answered.previousExposures());
        assertEquals(oldAttempts,jdbc.queryForObject("SELECT COUNT(*) FROM attempts",Integer.class));
    }
}
