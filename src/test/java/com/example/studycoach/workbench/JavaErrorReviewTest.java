package com.example.studycoach.workbench;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class JavaErrorReviewTest {
    @Autowired JdbcTemplate db;
    @Autowired WorkbenchCatalog catalog;
    @Autowired ObjectMapper mapper;
    @Autowired MockMvc mvc;
    @Autowired JavaErrorReview review;
    static final String INDEX="테스트 1 실행 오류: Exception in thread \"main\" java.lang.ArrayIndexOutOfBoundsException: private-text\r\n\tat Main.main(Main.java:7)";
    static final String OUTPUT="테스트 1 불일치. 입력 경계값·중복·공백·집계 조건을 확인하세요.";
    void add(long id,int days,String feedback)throws Exception{
        var task=catalog.task(id);
        insert(id,days,feedback,mapper.writeValueAsString(task));
    }
    void insert(long id,int days,String feedback,String snapshot){
        int total=catalog.task(id).totalTests();
        db.update("""
            INSERT INTO workbench_submissions(task_id,task_snapshot,source_code,passed_tests,total_tests,feedback,created_at)
            VALUES(?,?,?,?,?,?,?)
            """,id,snapshot,"private-source",feedback.equals("pass")?total:0,total,feedback,
                LocalDate.now().minusDays(days).atStartOfDay());
    }
    @Test void scopesSymptomsByConceptAndTracksReturnAfterPassingInStableOrder()throws Exception{
        add(1101,3,INDEX);
        add(1101,3,"pass");
        add(1101,3,INDEX);
        add(1102,1,INDEX);
        add(1102,0,"pass");
        add(1103,0,INDEX);
        add(1103,0,OUTPUT);
        add(1104,0,OUTPUT);
        var groups=review.review().getBody().groups();
        assertEquals(3,groups.size());
        var repeated=groups.getFirst();
        assertEquals("deep-flow",repeated.lesson());
        assertEquals(4,repeated.occurrences());
        assertEquals(3,repeated.days());
        assertEquals("[RETURNED, OTHER_FAILURE, PASSED]",repeated.exercises().stream().map(e->e.state().name()).toList().toString());
        assertEquals(1101,repeated.exercises().getFirst().id());
        assertEquals(2,repeated.exercises().getFirst().occurrences());
        add(1101,0,"pass");
        assertEquals(JavaErrorReview.Signal.OUTPUT,review.review().getBody().groups().getFirst().signal());
    }
    @Test void excludesOldMalformedAndSqlRecordsAndNeverDisclosesSourceOrDiagnostics()throws Exception{
        add(2101,0,INDEX);
        insert(1101,0,INDEX,"{bad");
        insert(1101,0,INDEX,mapper.writeValueAsString(catalog.task(1102)));
        insert(1101,0,INDEX,mapper.writeValueAsString(catalog.task(1101)).replace(catalog.task(1101).revision(),"old"));
        add(1101,0,INDEX);
        add(1101,0,"테스트 1 실행 오류: 시간 제한 초과");
        String body=mvc.perform(get("/api/workbench/insights/java-errors")).andExpect(status().isOk())
            .andExpect(header().string("Cache-Control","no-store")).andExpect(jsonPath("$.submissions").value(2))
            .andExpect(jsonPath("$.unclassified").value(1)).andExpect(jsonPath("$.groups[0].occurrences").value(1))
            .andExpect(jsonPath("$.groups[0].exercises[0].state").value("OTHER_FAILURE"))
            .andReturn().getResponse().getContentAsString();
        for(String secret:new String[]{"private-text","private-source","Main.java","feedback","taskSnapshot"})assertFalse(body.contains(secret));
        assertEquals(6,db.queryForObject("SELECT COUNT(*) FROM workbench_submissions",Integer.class));
    }
    @Test void requiresRecognizedFeedbackAndLocation(){
        assertEquals(JavaErrorReview.Signal.CAPTURE,JavaErrorReview.classify(0,
            "테스트 1 실행 오류: /tmp/Main.java:2: error: local variables referenced from a lambda expression must be final or effectively final"));
        assertEquals(JavaErrorReview.Signal.TYPES,JavaErrorReview.classify(1,"테스트 2 실행 오류: Main.java:1: error: incompatible types: int cannot be converted"));
        assertNull(JavaErrorReview.classify(1,INDEX));
        assertNull(JavaErrorReview.classify(0,INDEX.split("\\r")[0]));
        assertNull(JavaErrorReview.classify(0,"테스트 1 실행 오류: java.lang.NullPointerException"));
        assertNull(JavaErrorReview.classify(0,"테스트 1 실행 오류: /tmp/Main.java:2: error: unexpected input"));
        assertEquals(0,review.review().getBody().submissions());
    }
}
