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

class RecallVariantsUpgradeTest {
    @TempDir Path temp;
    @Test void pr16FileDatabaseKeepsPendingAndAssessedSessionsWithUnknownMetadataNull() {
        String url="jdbc:h2:file:"+temp.resolve("before-variants").toString().replace('\\','/')+";DB_CLOSE_ON_EXIT=FALSE";
        DataSource db=new SimpleDriverDataSource(new org.h2.Driver(),url,"sa","");
        run(db,"schema.sql","schema-curriculum.sql","schema-v1.sql","schema-v1-concepts.sql","schema-v1-variants.sql","schema-v1-targeted-practice.sql","schema-v2-recall.sql",
                "data-v1-practice-link-backfill.sql","data.sql","data-curriculum.sql","data-v1.sql","data-v1-concepts.sql","data-v1-variants.sql","data-v1-targeted-practice.sql","data-v2-recall.sql");
        var jdbc=new JdbcTemplate(db);
        for(long q:new long[]{1001,1002}) jdbc.update("""
                INSERT INTO recall_sessions(id,question_id,title_snapshot,prompt_snapshot,reference_snapshot,rubric_snapshot,version_snapshot,practice_id_snapshot)
                SELECT id,id,title,prompt,reference_answer,rubric,version_label,practice_question_id FROM recall_questions WHERE id=?
                """,q);
        jdbc.update("UPDATE recall_sessions SET answer='keep answer',answered_at=CURRENT_TIMESTAMP,self_rating='GOOD',assessed_at=CURRENT_TIMESTAMP,next_review_snapshot=DATEADD('DAY',2,CURRENT_TIMESTAMP),schedule_changed=TRUE WHERE id=1001");
        jdbc.update("INSERT INTO recall_review_schedules(question_id,streak,next_review_at) VALUES (1001,1,DATEADD('DAY',2,CURRENT_TIMESTAMP))");
        var old=jdbc.queryForMap("SELECT * FROM recall_sessions WHERE id=1001");
        var review=jdbc.queryForMap("SELECT * FROM recall_review_schedules WHERE question_id=1001");
        for(int reopen=0;reopen<2;reopen++) {
            DataSource reopened=new SimpleDriverDataSource(new org.h2.Driver(),url,"sa","");
            run(reopened,"schema-v2-recall.sql","schema-v2-recall-variants.sql","data-v2-recall.sql","data-v2-recall-variants.sql");
            var again=new JdbcTemplate(reopened);
            var row=again.queryForMap("SELECT * FROM recall_sessions WHERE id=1001");
            old.forEach((key,value)->assertEquals(value,row.get(key),key));
            var service=new RecallService(again);
            assertNull(service.get(1001).difficulty());
            assertNull(service.get(1001).previousExposures());
            assertNull(service.get(1001).variantKey());
            assertEquals("keep answer",service.get(1001).answer());
            assertEquals(1002,service.start(1002).id());
            assertNull(service.get(1002).feedback());
            assertEquals(review,again.queryForMap("SELECT * FROM recall_review_schedules WHERE question_id=1001"));
            var next=service.start(1001);
            assertEquals("APPLY_01",next.variantKey());
            assertEquals(0L,next.previousExposures());
            assertEquals(6,again.queryForObject("SELECT COUNT(*) FROM recall_question_variants",Integer.class));
        }
    }
    private static void run(DataSource db,String... scripts) {
        var populator=new ResourceDatabasePopulator();
        for(String script:scripts) populator.addScript(new ClassPathResource(script));
        populator.execute(db);
    }
}
