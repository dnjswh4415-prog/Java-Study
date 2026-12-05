package com.example.studycoach.workbench;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class LearningInsightsTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired LearningInsightsService service;
    @Autowired WorkbenchCatalog catalog;
    @Autowired ObjectMapper mapper;
    @Autowired MockMvc mvc;

    LearningInsightsService.Concept concept(String key){
        return service.dashboard().concepts().stream().filter(c->c.key().equals(key)).findFirst().orElseThrow();
    }
    LearningInsightsService.Mode mode(LearningInsightsService.Concept c,String mode){
        return c.modes().stream().filter(m->m.mode().equals(mode)).findFirst().orElseThrow();
    }
    void attempt(long id,boolean correct,int days){
        jdbc.update("INSERT INTO attempts(question_id,selected_choice,is_correct,created_at) VALUES(?,?,?,?)",
                id,1,correct,Timestamp.valueOf(LocalDateTime.now().minusDays(days)));
    }
    void coding(long id,String snapshot,int passed,int total,int days){
        jdbc.update("INSERT INTO workbench_submissions(task_id,task_snapshot,source_code,passed_tests,total_tests,feedback,created_at) VALUES(?,?,?,?,?,?,?)",
                id,snapshot,"private-source",passed,total,"test",Timestamp.valueOf(LocalDateTime.now().minusDays(days)));
    }
    String snapshot(long id)throws Exception{return mapper.writeValueAsString(catalog.task(id));}
    void recall(String variant,String rating,int days){
        jdbc.update("""
            INSERT INTO recall_sessions(question_id,title_snapshot,prompt_snapshot,reference_snapshot,rubric_snapshot,
            version_snapshot,practice_id_snapshot,answer,self_rating,created_at,answered_at,assessed_at,variant_key_snapshot)
            VALUES(1002,'title','prompt','ref','rubric','v',107,'answer',?,?,?,?,?)
            """,rating,Timestamp.valueOf(LocalDateTime.now().minusDays(days)),Timestamp.valueOf(LocalDateTime.now().minusDays(days)),
                Timestamp.valueOf(LocalDateTime.now().minusDays(days)),variant);
    }
    @Test void emptyDataIsNotWeaknessAndReadingIsOnlyActivity() throws Exception {
        jdbc.update("MERGE INTO workbench_progress(lesson_id) KEY(lesson_id) VALUES('string-value')");
        var c=concept("JAVA_EQUALS");
        assertTrue(c.read());assertEquals("UNOBSERVED",c.status());assertTrue(c.modes().isEmpty());
        mvc.perform(get("/api/workbench/insights")).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control","no-store"))
                .andExpect(jsonPath("$.recommendations.length()").value(3))
                .andExpect(jsonPath("$.counts.readingMarks").isNumber());
    }
    @Test void latestSameQuestionClearsOldFailureButNotOtherMode() throws Exception {
        attempt(107,false,3);attempt(107,true,1);
        coding(1101,snapshot(1101),0,4,2);
        var c=concept("JAVA_EQUALS");
        assertEquals(2,mode(c,"PRACTICE").events());assertEquals(1,mode(c,"PRACTICE").distinctItems());
        assertEquals(0,mode(c,"PRACTICE").unresolvedItems());assertEquals("REVISIT",c.status());
        assertEquals("#/practice/1101",c.next().href());
        coding(1101,snapshot(1101),4,4,0);
        assertEquals("MULTIPLE_MODES",concept("JAVA_EQUALS").status());
    }
    @Test void recallVariantsAreSeparateAndUnknownHistoryNotInvented() {
        recall("BASE","AGAIN",4);recall("BASE","GOOD",1);
        recall("APPLICATION","HARD",2);recall(null,"GOOD",3);
        var c=concept("JAVA_EQUALS");var m=mode(c,"RECALL");
        assertEquals(4,m.events());assertEquals(3,m.distinctItems());assertEquals(1,m.unknownItems());
        assertEquals(1,m.unresolvedItems());assertEquals("REVISIT",c.status());
        assertEquals("/recall.html?questionId=1002",c.next().href());
    }
    @Test void oldTaskRevisionIsExcludedAndDueScheduleStillVisible() throws Exception {
        coding(1101,"{\"revision\":\"obsolete\"}",4,4,0);
        var c=concept("JAVA_EQUALS");
        assertEquals(1,c.olderSubmissions());assertEquals("UNOBSERVED",c.status());
        jdbc.update("MERGE INTO workbench_reviews(task_id,due_date) KEY(task_id) VALUES(1101,?)",LocalDate.now());
        c=concept("JAVA_EQUALS");
        assertEquals("DUE",c.status());assertTrue(mode(c,"CODING").due());assertEquals(0,mode(c,"CODING").events());
    }
    @Test void completedDiagnosticOnlyAndSeparateQuestionOutcomes() {
        Long a=diagnostic(112,false,true), b=diagnostic(116,true,true);
        diagnostic(112,true,false);
        var c=concept("JAVA_EQUALS");var m=mode(c,"DIAGNOSTIC");
        assertEquals(2,m.events());assertEquals(2,m.distinctItems());assertEquals(1,m.unresolvedItems());
        assertEquals("REVISIT",c.status());
        assertEquals("/index.html?practice=107",c.next().href());
    }
    long diagnostic(long question,boolean correct,boolean completed){
        var key=new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(c->{var ps=c.prepareStatement("INSERT INTO diagnostic_sessions(completed_at) VALUES(?)",new String[]{"ID"});
            ps.setTimestamp(1,completed?Timestamp.valueOf(LocalDateTime.now()):null);return ps;},key);
        long id=key.getKey().longValue();
        jdbc.update("INSERT INTO diagnostic_items(session_id,question_id,display_order,correct_choice_snapshot,explanation_snapshot,selected_choice,is_correct) VALUES(?,?,1,1,'snapshot',1,?)",id,question,correct);
        jdbc.update("INSERT INTO diagnostic_item_concepts(session_id,question_id,concept_key,concept_title) VALUES(?,?,'JAVA_EQUALS','문자열')",id,question);
        return id;
    }
    @Test void readingAndApiDoNotMutateOriginalRecordsOrExposeCode() throws Exception {
        attempt(101,false,1);coding(3101,snapshot(3101),1,4,0);
        var count=jdbc.queryForObject("SELECT COUNT(*) FROM workbench_submissions",Long.class);
        String response=mvc.perform(get("/api/workbench/insights")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertFalse(response.contains("private-source"));
        assertEquals(count,jdbc.queryForObject("SELECT COUNT(*) FROM workbench_submissions",Long.class));
        assertEquals("REVISIT",concept("PRACTICE_101").status());
        assertEquals("REVISIT",concept("WB_deep-references").status());
    }
}
