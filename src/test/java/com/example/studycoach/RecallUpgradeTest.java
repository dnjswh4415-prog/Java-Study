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

class RecallUpgradeTest {
    @TempDir Path temp;
    private static final String[] OLD_SCHEMA={"schema.sql","schema-curriculum.sql","schema-v1.sql","schema-v1-concepts.sql","schema-v1-variants.sql","schema-v1-targeted-practice.sql"};
    private static final String[] OLD_DATA={"data-v1-practice-link-backfill.sql","data.sql","data-curriculum.sql","data-v1.sql","data-v1-concepts.sql","data-v1-variants.sql","data-v1-targeted-practice.sql"};

    @Test void syntheticFileDatabaseUpgradeAndReopenPreserveOldDataAndRecallSnapshots() {
        String url="jdbc:h2:file:"+temp.resolve("study").toString().replace('\\','/')+";DB_CLOSE_ON_EXIT=FALSE";
        DataSource db=new SimpleDriverDataSource(new org.h2.Driver(),url,"sa","");
        run(db,OLD_SCHEMA); run(db,OLD_DATA);
        var jdbc=new JdbcTemplate(db);
        jdbc.update("INSERT INTO attempts(id,question_id,selected_choice,is_correct,learner_reason) VALUES (91001,101,1,TRUE,'keep reason')");
        jdbc.update("INSERT INTO review_schedules(question_id,streak,next_review_at) VALUES (101,2,DATEADD('DAY',5,CURRENT_TIMESTAMP))");
        jdbc.update("INSERT INTO diagnostic_sessions(id,completed_at) VALUES (91002,CURRENT_TIMESTAMP)");
        jdbc.update("INSERT INTO diagnostic_items(session_id,question_id,display_order,correct_choice_snapshot,explanation_snapshot,selected_choice,is_correct) VALUES (91002,111,1,2,'keep diagnostic',1,FALSE)");
        jdbc.update("INSERT INTO diagnostic_item_concepts VALUES (91002,111,'JAVA_RESOURCES','keep concept')");
        jdbc.update("INSERT INTO diagnostic_item_practice_links VALUES (91002,111,105,'UPGRADE_CURRENT')");
        var oldAttempt=jdbc.queryForMap("SELECT * FROM attempts WHERE id=91001");
        var oldReview=jdbc.queryForMap("SELECT * FROM review_schedules WHERE question_id=101");
        var oldDiagnostic=jdbc.queryForMap("SELECT * FROM diagnostic_items WHERE session_id=91002");
        run(db,"schema-v2-recall.sql","schema-v2-recall-variants.sql","data-v2-recall.sql","data-v2-recall-variants.sql");
        var service=new RecallService(jdbc);
        long id=service.start(1002).id();
        service.submit(id,"내가 쓴 문자열 설명"); service.assess(id,RecallService.Rating.GOOD);
        var saved=jdbc.queryForMap("SELECT * FROM recall_sessions WHERE id=?",id);
        var savedReview=jdbc.queryForMap("SELECT * FROM recall_review_schedules WHERE question_id=1002");
        long pending=service.start(2001).id();
        service.submit(pending,"검토 대기 답변");
        var waiting=jdbc.queryForMap("SELECT * FROM recall_sessions WHERE id=?",pending);
        // A future content edit must not rewrite the submitted reference or prompt snapshots.
        jdbc.update("UPDATE recall_questions SET reference_answer='new reference',prompt='new prompt' WHERE id=1002");
        for(int reopen=0;reopen<2;reopen++) {
            DataSource reopened=new SimpleDriverDataSource(new org.h2.Driver(),url,"sa","");
            run(reopened,OLD_SCHEMA);run(reopened,"schema-v2-recall.sql","schema-v2-recall-variants.sql");run(reopened,OLD_DATA);run(reopened,"data-v2-recall.sql","data-v2-recall-variants.sql");
            var again=new JdbcTemplate(reopened);
            assertEquals(oldAttempt,again.queryForMap("SELECT * FROM attempts WHERE id=91001"));
            assertEquals(oldReview,again.queryForMap("SELECT * FROM review_schedules WHERE question_id=101"));
            assertEquals(oldDiagnostic,again.queryForMap("SELECT * FROM diagnostic_items WHERE session_id=91002"));
            assertEquals(105,new DiagnosticService(again).get(91002).feedback().getFirst().practiceQuestionId());
            assertEquals(saved,again.queryForMap("SELECT * FROM recall_sessions WHERE id=?",id));
            assertEquals(waiting,again.queryForMap("SELECT * FROM recall_sessions WHERE id=?",pending));
            assertEquals(savedReview,again.queryForMap("SELECT * FROM recall_review_schedules WHERE question_id=1002"));
            assertEquals(pending,new RecallService(again).start(2001).id());
            assertEquals(12,again.queryForObject("SELECT COUNT(*) FROM recall_questions",Integer.class));
            assertEquals("내가 쓴 문자열 설명",new RecallService(again).get(id).answer());
        }
    }
    private static void run(DataSource db,String... scripts) {
        var populator=new ResourceDatabasePopulator();
        for(String script:scripts) populator.addScript(new ClassPathResource(script));
        populator.execute(db);
    }
}
