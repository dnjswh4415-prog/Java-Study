package com.example.studycoach;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DiagnosticConceptUpgradeTest {
    @Test void upgradingAnExistingDatabaseBackfillsOnlyMissingLabelsWithoutChangingHistory() {
        DataSource db = new SimpleDriverDataSource(new org.h2.Driver(),
                "jdbc:h2:mem:diagnostic_concept_upgrade_test;DB_CLOSE_DELAY=-1", "sa", "");
        JdbcTemplate jdbc = new JdbcTemplate(db);
        run(db, "schema.sql", "schema-curriculum.sql", "data.sql", "data-curriculum.sql", "data-v1.sql");
        jdbc.update("INSERT INTO attempts(id,question_id,selected_choice,is_correct) VALUES (76001,101,1,TRUE)");
        jdbc.update("INSERT INTO diagnostic_sessions(id,completed_at) VALUES (76002,CURRENT_TIMESTAMP)");
        jdbc.update("""
                INSERT INTO diagnostic_items(session_id,question_id,display_order,correct_choice_snapshot,
                  explanation_snapshot,selected_choice,is_correct) VALUES (76002,111,1,2,'과거 해설',1,FALSE)
                """);
        run(db, "schema-v1-concepts.sql", "data-v1-concepts.sql");
        assertEquals("JAVA_RESOURCES", jdbc.queryForObject("""
                SELECT concept_key FROM diagnostic_item_concepts WHERE session_id=76002 AND question_id=111
                """, String.class));
        // Simulate an editorial rename: history must not be overwritten by seed MERGE on restart.
        jdbc.update("""
                UPDATE diagnostic_item_concepts SET concept_title='옛날 분류'
                 WHERE session_id=76002 AND question_id=111
                """);
        run(db, "schema-v1-concepts.sql", "data-v1-concepts.sql");
        assertEquals("옛날 분류", jdbc.queryForObject("""
                SELECT concept_title FROM diagnostic_item_concepts WHERE session_id=76002 AND question_id=111
                """, String.class));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM diagnostic_item_concepts WHERE session_id=76002", Integer.class));
        assertEquals("과거 해설", jdbc.queryForObject("SELECT explanation_snapshot FROM diagnostic_items WHERE session_id=76002", String.class));
        assertEquals(1, jdbc.queryForObject("SELECT selected_choice FROM diagnostic_items WHERE session_id=76002", Integer.class));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM attempts WHERE id=76001", Integer.class));
    }

    private static void run(DataSource db, String... scripts) {
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
        for (String script : scripts) populator.addScript(new ClassPathResource(script));
        populator.execute(db);
    }
}
