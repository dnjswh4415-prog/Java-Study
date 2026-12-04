package com.example.studycoach;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.*;

class V1TargetedPracticeUpgradeTest {
    private static final String[] OLD_SCHEMA = {"schema.sql", "schema-curriculum.sql", "schema-v1.sql", "schema-v1-concepts.sql", "schema-v1-variants.sql"};
    private static final String[] OLD_DATA = {"data.sql", "data-curriculum.sql", "data-v1.sql", "data-v1-concepts.sql", "data-v1-variants.sql"};

    @Test void upgradeCapturesExistingLinksBeforeSeedResetAndPreservesHistoryAcrossRestarts() {
        DataSource db = new SimpleDriverDataSource(new org.h2.Driver(), "jdbc:h2:mem:v1_targeted_upgrade;DB_CLOSE_DELAY=-1", "sa", "");
        var jdbc = new JdbcTemplate(db);
        run(db, OLD_SCHEMA);
        run(db, OLD_DATA);
        jdbc.update("INSERT INTO attempts(id,question_id,selected_choice,is_correct,learner_reason) VALUES (88001,104,1,FALSE,'keep reason')");
        jdbc.update("INSERT INTO review_schedules(question_id,streak,next_review_at) VALUES (104,0,DATEADD('DAY',7,CURRENT_TIMESTAMP))");
        jdbc.update("INSERT INTO diagnostic_sessions(id,completed_at) VALUES (88002,CURRENT_TIMESTAMP)");
        jdbc.update("INSERT INTO diagnostic_items(session_id,question_id,display_order,correct_choice_snapshot,explanation_snapshot,selected_choice,is_correct,prior_exposure_count) VALUES (88002,111,1,2,'keep explanation',1,FALSE,2)");
        jdbc.update("INSERT INTO diagnostic_item_concepts VALUES (88002,111,'JAVA_RESOURCES','keep title')");
        jdbc.update("INSERT INTO diagnostic_ai_guides(session_id,model,guidance) VALUES (88002,'qwen3:4b','keep guide')");
        // A customized pre-upgrade link must be captured before the standard seeds overwrite it.
        jdbc.update("UPDATE diagnostic_practice_links SET practice_question_id=105 WHERE diagnostic_question_id=111");
        var oldQuestions = jdbc.queryForList("SELECT * FROM questions ORDER BY id");
        var oldAttempt = jdbc.queryForMap("SELECT * FROM attempts WHERE id=88001");
        var oldItem = jdbc.queryForMap("SELECT * FROM diagnostic_items WHERE session_id=88002");
        var oldReview = jdbc.queryForMap("SELECT * FROM review_schedules WHERE question_id=104");
        for (int restart=0; restart<2; restart++) {
            run(db, OLD_SCHEMA);
            run(db, "schema-v1-targeted-practice.sql");
            run(db, "data-v1-practice-link-backfill.sql"); // actual application order is significant
            run(db, OLD_DATA);
            run(db, "data-v1-targeted-practice.sql");
            assertEquals(20, jdbc.queryForObject("SELECT COUNT(*) FROM question_meta WHERE track='PRACTICE'", Integer.class));
            assertEquals(24, jdbc.queryForObject("SELECT COUNT(*) FROM question_meta WHERE track='DIAGNOSTIC'", Integer.class));
            assertEquals(20, jdbc.queryForObject("SELECT COUNT(*) FROM concept_cards", Integer.class));
            assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM diagnostic_item_practice_links", Integer.class));
            assertEquals(105, jdbc.queryForObject("SELECT practice_question_id FROM diagnostic_item_practice_links WHERE session_id=88002", Integer.class));
            assertEquals("UPGRADE_CURRENT", jdbc.queryForObject("SELECT snapshot_basis FROM diagnostic_item_practice_links WHERE session_id=88002", String.class));
            assertEquals(106, jdbc.queryForObject("SELECT practice_question_id FROM diagnostic_practice_links WHERE diagnostic_question_id=111", Integer.class));
            assertEquals(oldAttempt, jdbc.queryForMap("SELECT * FROM attempts WHERE id=88001"));
            assertEquals(oldItem, jdbc.queryForMap("SELECT * FROM diagnostic_items WHERE session_id=88002"));
            assertEquals(oldReview, jdbc.queryForMap("SELECT * FROM review_schedules WHERE question_id=104"));
            assertEquals(oldQuestions, jdbc.queryForList("SELECT * FROM questions WHERE id NOT IN (106,107,206,306,307) ORDER BY id"));
            assertEquals("keep guide", jdbc.queryForObject("SELECT guidance FROM diagnostic_ai_guides WHERE session_id=88002", String.class));
            var legacy = new DiagnosticService(jdbc).get(88002);
            assertEquals(105, legacy.feedback().getFirst().practiceQuestionId());
            assertEquals("keep title", legacy.feedback().getFirst().conceptTitle());
            assertEquals(0, legacy.correctCount());
            assertEquals(105, new StudyPlanService(jdbc).build(1).items().getFirst().questionId());
        }
    }

    private static void run(DataSource db, String... scripts) {
        var populator = new ResourceDatabasePopulator();
        for (String script : scripts) populator.addScript(new ClassPathResource(script));
        populator.execute(db);
    }
}
