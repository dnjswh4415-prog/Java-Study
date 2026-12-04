package com.example.studycoach;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class V1LearningUpgradeTest {
    @Test void additiveSchemaPreservesEarlierAttemptsDiagnosticsAndTutorHistoryOnRestart() {
        DataSource db = new SimpleDriverDataSource(new org.h2.Driver(),
                "jdbc:h2:mem:v1_learning_upgrade_test;DB_CLOSE_DELAY=-1", "sa", "");
        JdbcTemplate jdbc = new JdbcTemplate(db);
        run(db, "schema.sql", "schema-curriculum.sql", "data.sql", "data-curriculum.sql", "data-v1.sql");
        jdbc.update("INSERT INTO attempts(id,question_id,selected_choice,is_correct) VALUES (80001,101,1,TRUE)");
        jdbc.update("INSERT INTO diagnostic_sessions(id,completed_at) VALUES (80002,CURRENT_TIMESTAMP)");
        jdbc.update("INSERT INTO diagnostic_items(session_id,question_id,display_order,correct_choice_snapshot," +
                "explanation_snapshot,selected_choice,is_correct) VALUES (80002,111,1,2,'보존할 해설',1,FALSE)");
        run(db, "schema.sql", "schema-curriculum.sql", "schema-v1.sql", "data.sql", "data-curriculum.sql", "data-v1.sql");
        jdbc.update("INSERT INTO v1_tutor_messages(id,concept_id,question,answer,model) VALUES (80003,102,'질문','응답','qwen3:4b')");
        run(db, "schema.sql", "schema-curriculum.sql", "schema-v1.sql", "data.sql", "data-curriculum.sql", "data-v1.sql");
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM attempts WHERE id=80001", Integer.class));
        assertEquals("보존할 해설", jdbc.queryForObject("SELECT explanation_snapshot FROM diagnostic_items WHERE session_id=80002", String.class));
        assertEquals("응답", jdbc.queryForObject("SELECT answer FROM v1_tutor_messages WHERE id=80003", String.class));
        assertEquals(12, jdbc.queryForObject("SELECT COUNT(*) FROM question_meta WHERE track='DIAGNOSTIC'", Integer.class));
    }

    private static void run(DataSource db, String... scripts) {
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
        for (String script : scripts) populator.addScript(new ClassPathResource(script));
        populator.execute(db);
    }
}
