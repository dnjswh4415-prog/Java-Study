package com.example.studycoach;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.*;

class DiagnosticVariantsUpgradeTest {
    @Test void upgradeAndRestartPreserveHistoryAndUnknownExposureWithoutDuplicates() {
        DataSource db = new SimpleDriverDataSource(new org.h2.Driver(),
                "jdbc:h2:mem:diagnostic_variants_upgrade;DB_CLOSE_DELAY=-1", "sa", "");
        JdbcTemplate jdbc = new JdbcTemplate(db);
        run(db, "schema.sql", "schema-curriculum.sql", "schema-v1.sql", "schema-v1-concepts.sql",
                "data.sql", "data-curriculum.sql", "data-v1.sql", "data-v1-concepts.sql");
        jdbc.update("INSERT INTO attempts(id,question_id,selected_choice,is_correct) VALUES (77001,101,1,TRUE)");
        jdbc.update("INSERT INTO diagnostic_sessions(id,completed_at) VALUES (77002,CURRENT_TIMESTAMP)");
        jdbc.update("INSERT INTO diagnostic_items(session_id,question_id,display_order,correct_choice_snapshot,explanation_snapshot,selected_choice,is_correct) VALUES (77002,111,1,2,'old explanation',1,FALSE)");
        jdbc.update("INSERT INTO diagnostic_item_concepts VALUES (77002,111,'JAVA_RESOURCES','old title')");
        var beforeItem = jdbc.queryForMap("SELECT question_id,display_order,correct_choice_snapshot,explanation_snapshot,selected_choice,is_correct FROM diagnostic_items WHERE session_id=77002");
        var beforeSession = jdbc.queryForMap("SELECT * FROM diagnostic_sessions WHERE id=77002");
        var beforePractice = jdbc.queryForList("SELECT * FROM questions WHERE id IN (101,102,103,104,105,201,202,203,204,205,301,302,303,304,305) ORDER BY id");
        var beforeQuestions = jdbc.queryForList("SELECT * FROM questions WHERE id IN (111,112,113,114,211,212,213,214,311,312,313,314) ORDER BY id");
        for (int restart = 0; restart < 2; restart++) {
            run(db, "schema.sql", "schema-curriculum.sql", "schema-v1.sql", "schema-v1-concepts.sql", "schema-v1-variants.sql",
                    "data.sql", "data-curriculum.sql", "data-v1.sql", "data-v1-concepts.sql", "data-v1-variants.sql");
            assertEquals(24, jdbc.queryForObject("SELECT COUNT(*) FROM question_meta WHERE track='DIAGNOSTIC'", Integer.class));
            assertEquals(24, jdbc.queryForObject("SELECT COUNT(*) FROM diagnostic_concept_tags", Integer.class));
            assertEquals(24, jdbc.queryForObject("SELECT COUNT(*) FROM diagnostic_practice_links", Integer.class));
            assertNull(jdbc.queryForObject("SELECT prior_exposure_count FROM diagnostic_items WHERE session_id=77002", Long.class));
            assertEquals(beforeItem, jdbc.queryForMap("SELECT question_id,display_order,correct_choice_snapshot,explanation_snapshot,selected_choice,is_correct FROM diagnostic_items WHERE session_id=77002"));
            assertEquals(beforeSession, jdbc.queryForMap("SELECT * FROM diagnostic_sessions WHERE id=77002"));
            assertEquals(beforePractice, jdbc.queryForList("SELECT * FROM questions WHERE id IN (101,102,103,104,105,201,202,203,204,205,301,302,303,304,305) ORDER BY id"));
            assertEquals(beforeQuestions, jdbc.queryForList("SELECT * FROM questions WHERE id IN (111,112,113,114,211,212,213,214,311,312,313,314) ORDER BY id"));
            assertEquals("old title", jdbc.queryForObject("SELECT concept_title FROM diagnostic_item_concepts WHERE session_id=77002", String.class));
            assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM attempts WHERE id=77001", Integer.class));
        }
        // The current reader also requires the additive link-snapshot schema.
        run(db, "schema-v1-targeted-practice.sql", "data-v1-practice-link-backfill.sql", "data-v1-targeted-practice.sql");
        var legacy = new DiagnosticService(jdbc).get(77002);
        assertNull(legacy.feedback().getFirst().priorExposureCount());
        assertEquals(0, legacy.correctCount());
    }

    private static void run(DataSource db, String... scripts) {
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
        for (String script : scripts) populator.addScript(new ClassPathResource(script));
        populator.execute(db);
    }
}
