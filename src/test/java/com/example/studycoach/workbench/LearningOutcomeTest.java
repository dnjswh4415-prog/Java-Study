package com.example.studycoach.workbench;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class LearningOutcomeTest {
 @Autowired LearningOutcomeService service;
 @Autowired JdbcTemplate db;
 @Autowired MockMvc mvc;
 @Test void rejectsUnverifiableCaseChangesAndDoesNotCountTiedTimestamps()throws Exception{
  var mapper=new com.fasterxml.jackson.databind.ObjectMapper();
  var checks=SpringProjectRunner.CHECKS.get("seat-cancellation");
  var at=LocalDate.now().atStartOfDay();
  var first=new TransferEvidence.Attempt("one","seat-cancellation","H2","STANDALONE",10,10,at);
  var tied=new TransferEvidence.Attempt("tie","seat-cancellation","MYSQL","STANDALONE",10,10,at);
  var last=new TransferEvidence.Attempt("two","seat-cancellation","H2","STANDALONE",10,10,at.plusHours(1));
  var rows=new ArrayList<>(checks.stream().map(c->Map.of("id",c.id(),"status","PASS")).toList());
  var good=mapper.writeValueAsString(rows);
  rows.set(0,rows.get(1));
  for(String invalid:List.of("{","[]",mapper.writeValueAsString(rows),good.replaceFirst("PASS","FAIL"))){
   var comparison=TransferEvidence.compare(first,List.of(first,tied,last),id->id.equals("one")?good:invalid,mapper);
   assertEquals(0,comparison.priorOtherEngine());
   assertFalse(comparison.latestVerified());
   assertFalse(comparison.comparable());
   assertTrue(comparison.regressed().isEmpty());
  }
 }
 @Test void comparesCaseIdentitiesAndEarlierExposureWithoutReturningSourceOrHints()throws Exception{
  var checks=SpringProjectRunner.CHECKS.get("bundle-reservation");
  int sequence=0;
  for(String type:List.of("old","training","other","first","latest","later-training")){
   var details=new ArrayList<Map<String,String>>();
   int failed=type.equals("latest")?1:0;
   for(int i=0;i<checks.size();i++)details.add(Map.of("id",checks.get(i).id(),
     "status",i==failed?"FAIL":"PASS","hint","not-in-report"));
   if(type.equals("latest"))Collections.reverse(details);
   db.update("""
     INSERT INTO spring_project_attempts(id,challenge_id,revision,source_json,result,passed,total,
       engine,created_at,training_context,case_json) VALUES(?,?,?,?,?,?,?,?,?,?,?)
     """,type,"bundle-reservation",type.equals("old")?"old":"bundle-v1","private-source","FAIL",11,12,
     type.equals("other")?"H2":"MYSQL",LocalDate.now().atStartOfDay().plusMinutes(sequence++),
     type.endsWith("training")?"PROGRESSIVE":"STANDALONE",new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(details));
  }
  var exam=service.compare(7).firstExams().stream().filter(e->e.mode().equals("INDEPENDENT_MYSQL")).findFirst().orElseThrow();
  var c=exam.comparison();
  assertEquals(2,c.attempts());assertEquals(1,c.priorTraining());assertEquals(1,c.priorOtherEngine());
  assertTrue(c.comparable());assertEquals(List.of(checks.getFirst().label()),c.fixed());
  assertEquals(List.of(checks.get(1).label()),c.regressed());assertEquals(c.regressed(),c.remaining());
  var body=mvc.perform(get("/api/workbench/learning-outcomes").param("days","7"))
   .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
  assertFalse(body.contains("private-source"));assertFalse(body.contains("not-in-report"));
  db.update("UPDATE spring_project_attempts SET case_json='bad' WHERE id='latest'");
  assertTrue(service.compare(7).firstExams().stream().noneMatch(e->e.comparison().comparable()));
 }
 @Test void firstAttemptsAreSeparateByIndependentExamAndExcludeProgressiveTraining(){
  int n=0;
  for(String id:List.of("seat-cancellation","bundle-reservation")){
   boolean bundle=id.equals("bundle-reservation");
   int total=bundle?12:10;
   for(String context:List.of("PROGRESSIVE","STANDALONE","STANDALONE")){
    int passed=n%3==1?2:total;
    db.update("INSERT INTO spring_project_attempts(id,challenge_id,revision,source_json,result,passed,total,engine,created_at,training_context) VALUES(?,?,?,?,?,?,?,?,?,?)",
      UUID.randomUUID().toString(),id,bundle?"bundle-v1":"seat-v1","{}",passed==total?"PASS":"FAIL",passed,total,"MYSQL",LocalDate.now().atStartOfDay().plusSeconds(n++),context);
   }
  }
  var report=service.compare(7);
  var exams=report.firstExams().stream().filter(e->e.mode().equals("INDEPENDENT_MYSQL")).toList();
  assertEquals(2,exams.size());
  assertTrue(exams.stream().allMatch(e->e.passed()==2));
  assertEquals(List.of(10,12),exams.stream().map(e->e.total()).sorted().toList());
  assertEquals(4,report.modes().stream().filter(m->m.mode().equals("INDEPENDENT_MYSQL")).findFirst().orElseThrow().recentAttempts());
 }
 @Test void onlySharedItemsAndLatestResultDriveChange(){
  var split=LocalDateTime.of(2026,12,1,0,0);
  var rows=List.of(
   new LearningOutcomeService.Observation("JAVA_CODING","a",split.minusDays(2),true),
   new LearningOutcomeService.Observation("JAVA_CODING","a",split.minusDays(1),false),
   new LearningOutcomeService.Observation("JAVA_CODING","a",split,true),
   new LearningOutcomeService.Observation("JAVA_CODING","b",split.minusDays(1),true),
   new LearningOutcomeService.Observation("JAVA_CODING","b",split.plusDays(1),false),
   new LearningOutcomeService.Observation("JAVA_CODING","new",split,true),
   new LearningOutcomeService.Observation("H2_CODING","a",split,true));
  var result=LearningOutcomeService.compareMode("JAVA_CODING",rows,split);
  assertEquals(3,result.previousAttempts());assertEquals(3,result.recentAttempts());
  assertEquals(2,result.pairedItems());assertEquals(1,result.beforePass());assertEquals(1,result.afterPass());
  assertEquals(1,result.improved());assertEquals(1,result.regressed());assertEquals(0.0,result.changePercentagePoints().doubleValue());
  assertNull(LearningOutcomeService.compareMode("H2_CODING",rows,split).changePercentagePoints());
 }
 @Test void currentRevisionMysqlPairsAndFirstIndependentAttemptsRemainDistinct()throws Exception{
  var day=LocalDate.now();
  db.update("INSERT INTO mysql_course_attempts(unit_id,revision,passed,total,created_at) VALUES(?,?,?,?,?)","transaction","mysql84-v1",0,2,day.minusDays(8).atStartOfDay());
  db.update("INSERT INTO mysql_course_attempts(unit_id,revision,passed,total,created_at) VALUES(?,?,?,?,?)","transaction","mysql84-v1",2,2,day.minusDays(1).atStartOfDay());
  db.update("INSERT INTO mysql_course_attempts(unit_id,revision,passed,total,created_at) VALUES(?,?,?,?,?)","transaction","obsolete",0,2,day.atStartOfDay());
  for(String engine:List.of("H2","MYSQL")){
   db.update("INSERT INTO spring_project_attempts(id,challenge_id,revision,source_json,result,passed,total,engine,created_at,training_context) VALUES(?,?,?,?,?,?,?,?,?,?)",UUID.randomUUID().toString(),"seat-cancellation","seat-v1","{}","PASS",10,10,engine,day.minusDays(9).atStartOfDay(),"PROGRESSIVE");
   db.update("INSERT INTO spring_project_attempts(id,challenge_id,revision,source_json,result,passed,total,engine,created_at) VALUES(?,?,?,?,?,?,?,?,?)",UUID.randomUUID().toString(),"seat-cancellation","seat-v1","{}","FAIL",1,8,engine,day.minusDays(8).atStartOfDay());
   db.update("INSERT INTO spring_project_attempts(id,challenge_id,revision,source_json,result,passed,total,engine,created_at) VALUES(?,?,?,?,?,?,?,?,?)",UUID.randomUUID().toString(),"seat-cancellation","seat-v1","{}","PASS",8,8,engine,day.minusDays(1).atStartOfDay());
  }
  var report=service.compare(7);
  var mysql=report.modes().stream().filter(m->m.mode().equals("MYSQL_EXECUTION")).findFirst().orElseThrow();
  assertEquals(1,mysql.pairedItems());assertEquals(1,mysql.recentAttempts());assertEquals(100.0,mysql.changePercentagePoints().doubleValue());
  assertEquals(2,report.firstExams().stream().filter(r->r.item().equals("seat-cancellation")&&r.passed()==1).count());
  for(int n:List.of(7,14,28))mvc.perform(get("/api/workbench/learning-outcomes").param("days",Integer.toString(n))).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"));
  mvc.perform(get("/api/workbench/learning-outcomes").param("days","8")).andExpect(status().isBadRequest());
 }
}
