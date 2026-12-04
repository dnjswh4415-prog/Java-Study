package com.example.studycoach;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import javax.sql.DataSource;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** A synthetic PR #17 file database, never the user's actual H2 file. */
class RecallCoverageUpgradeTest {
    @TempDir Path temp;
    private static final String[] SCHEMAS = {"schema.sql","schema-curriculum.sql","schema-v1.sql",
            "schema-v1-concepts.sql","schema-v1-variants.sql","schema-v1-targeted-practice.sql",
            "schema-v2-recall.sql","schema-v2-recall-variants.sql"};
    private static final String[] OLD_DATA = {"data-v1-practice-link-backfill.sql","data.sql","data-curriculum.sql",
            "data-v1.sql","data-v1-concepts.sql","data-v1-variants.sql","data-v1-targeted-practice.sql",
            "data-v2-recall.sql","data-v2-recall-variants.sql"};

    @Test void addSixPromptsAndReopenWithoutRewritingOldRowsPendingAnswersOrSchedules() {
        String url="jdbc:h2:file:"+temp.resolve("pr17").toString().replace('\\','/')+";DB_CLOSE_ON_EXIT=FALSE";
        DataSource db=database(url);
        run(db,SCHEMAS); run(db,OLD_DATA);
        var jdbc=new JdbcTemplate(db);
        var service=new RecallService(jdbc);
        long base=service.start(1001).id();
        service.submit(base,"기존 기초 답변"); service.assess(base,RecallService.Rating.GOOD);
        long applied=service.start(1001).id();
        service.submit(applied,"기존 적용 답변"); service.assess(applied,RecallService.Rating.GOOD);
        long pending=service.start(1003).id();
        service.submit(pending,"아직 자기평가하지 않은 답변");
        long open=service.start(2004).id();
        jdbc.update("INSERT INTO attempts(question_id,selected_choice,is_correct,learner_reason) VALUES(103,1,TRUE,'keep objective')");
        jdbc.update("INSERT INTO review_schedules(question_id,streak,next_review_at) VALUES(103,2,DATEADD('DAY',5,CURRENT_TIMESTAMP))");
        var sessions=jdbc.queryForList("SELECT * FROM recall_sessions ORDER BY id");
        var schedules=jdbc.queryForList("SELECT * FROM recall_review_schedules ORDER BY question_id");
        var attempts=jdbc.queryForList("SELECT * FROM attempts ORDER BY id");
        var reviews=jdbc.queryForList("SELECT * FROM review_schedules ORDER BY question_id");
        var questions=jdbc.queryForList("SELECT * FROM recall_questions ORDER BY id");
        var originalSix=jdbc.queryForList("SELECT * FROM recall_question_variants ORDER BY question_id,variant_key");
        assertEquals(6,originalSix.size());

        for(int pass=0;pass<2;pass++) {
            DataSource reopened=database(url);
            run(reopened,SCHEMAS); run(reopened,OLD_DATA); run(reopened,"data-v2-recall-coverage.sql");
            var again=new JdbcTemplate(reopened);
            assertEquals(sessions,again.queryForList("SELECT * FROM recall_sessions ORDER BY id"));
            assertEquals(schedules,again.queryForList("SELECT * FROM recall_review_schedules ORDER BY question_id"));
            assertEquals(attempts,again.queryForList("SELECT * FROM attempts ORDER BY id"));
            assertEquals(reviews,again.queryForList("SELECT * FROM review_schedules ORDER BY question_id"));
            assertEquals(questions,again.queryForList("SELECT * FROM recall_questions ORDER BY id"));
            assertEquals(originalSix,again.queryForList("SELECT * FROM recall_question_variants WHERE question_id IN(1001,1002,2001,2003,3001,3003) ORDER BY question_id,variant_key"));
            assertEquals(12,again.queryForObject("SELECT COUNT(*) FROM recall_question_variants",Integer.class));
            var resumed=new RecallService(again);
            assertEquals(24,resumed.questions().stream().mapToInt(RecallService.Question::variantCount).sum());
            assertEquals(pending,resumed.start(1003).id());
            assertEquals("ANSWERED",resumed.get(pending).status());
            assertEquals("아직 자기평가하지 않은 답변",resumed.get(pending).answer());
            assertEquals(open,resumed.start(2004).id());
            assertNull(resumed.get(open).feedback());
            assertEquals("BASE",resumed.get(pending).variantKey());
            assertEquals(0L,resumed.get(pending).previousExposures());
        }
        var after=new RecallService(new JdbcTemplate(database(url)));
        after.assess(pending,RecallService.Rating.GOOD);
        var next=after.start(1003);
        assertEquals("APPLY_01",next.variantKey());
        assertEquals(0L,next.previousExposures());
        assertNull(next.feedback());
        assertEquals("기존 적용 답변",after.get(applied).answer());
        assertEquals("ASSESSED",after.get(base).status());
    }
    private static DataSource database(String url) { return new SimpleDriverDataSource(new org.h2.Driver(),url,"sa",""); }
    private static void run(DataSource db,String... scripts) {
        var populator=new ResourceDatabasePopulator();
        for(String script:scripts) populator.addScript(new ClassPathResource(script));
        populator.execute(db);
    }
}
