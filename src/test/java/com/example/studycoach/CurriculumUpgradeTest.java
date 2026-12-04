package com.example.studycoach;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CurriculumUpgradeTest {
    @Test
    void upgradingAndRestartingPreservesPreviousAttemptAndDoesNotDuplicateSeeds() {
        DataSource db = new SimpleDriverDataSource(new org.h2.Driver(),
                "jdbc:h2:mem:curriculum_upgrade_test;DB_CLOSE_DELAY=-1", "sa", "");
        JdbcTemplate jdbc = new JdbcTemplate(db);
        run(db, "schema.sql", "data.sql");
        jdbc.update("INSERT INTO attempts(id,question_id,selected_choice,is_correct,learner_reason) " +
                "VALUES (9001,101,2,FALSE,'기존 메모')");
        run(db, "schema.sql", "schema-curriculum.sql", "data.sql", "data-curriculum.sql");
        run(db, "schema.sql", "schema-curriculum.sql", "data.sql", "data-curriculum.sql");
        assertEquals("기존 메모", jdbc.queryForObject(
                "SELECT learner_reason FROM attempts WHERE id=9001", String.class));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM attempts WHERE id=9001", Integer.class));
        assertEquals(15, jdbc.queryForObject("SELECT COUNT(*) FROM question_meta WHERE track='PRACTICE'", Integer.class));
        assertEquals(6, jdbc.queryForObject("SELECT COUNT(*) FROM question_meta WHERE track='DIAGNOSTIC'", Integer.class));
        assertEquals(10, jdbc.queryForObject("SELECT COUNT(*) FROM concept_links", Integer.class));
    }

    private static void run(DataSource db, String... scripts) {
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
        for (String script : scripts) populator.addScript(new ClassPathResource(script));
        populator.execute(db);
    }
}
