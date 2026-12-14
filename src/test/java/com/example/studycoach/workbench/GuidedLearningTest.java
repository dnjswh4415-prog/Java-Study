package com.example.studycoach.workbench;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @ActiveProfiles("test") @Transactional @AutoConfigureMockMvc
class GuidedLearningTest {
 @Autowired GuidedLearningService service;
 @Autowired JdbcTemplate db;
 @Autowired MockMvc mvc;
 @Test void fullSessionUsesOnlyCurrentStepMatchingEvidenceAndPreservesHistory()throws Exception{
  var first=service.start();String id=first.id();
  assertEquals(id,service.start().id());
  assertEquals(2,first.questions().size());
  var wrong=service.submit(id,0,List.of(2,0),null);
  assertEquals(0,wrong.stepIndex());assertEquals("REVISIT",wrong.events().getLast().evidence().outcome());
  assertEquals(1,service.submit(id,0,List.of(0,1),null).stepIndex());
  assertEquals(409,assertThrows(ResponseStatusException.class,()->service.submit(id,0,List.of(0,1),null)).getStatusCode().value());
  assertThrows(ResponseStatusException.class,()->service.submit(id,1,null,"short"));
  assertEquals(2,service.submit(id,1,null,"프록시와 예외 전파에 따른 트랜잭션 경계를 직접 설명합니다.").stepIndex());
  var entered=prepare(id);
  prediction("transaction","spring-boot-3.5-v1",true,entered.minusDays(1));
  prediction("transaction","obsolete",true,entered.plusSeconds(1));
  assertEquals("UNOBSERVED",service.get(id).observation().outcome());
  assertEquals(409,assertThrows(ResponseStatusException.class,()->service.submit(id,2,null,null)).getStatusCode().value());
  prediction("transaction","spring-boot-3.5-v1",false,entered.plusSeconds(2));
  assertEquals(2,service.submit(id,2,null,null).stepIndex());
  prediction("transaction","spring-boot-3.5-v1",true,entered.plusSeconds(3));
  assertEquals(3,service.submit(id,2,null,null).stepIndex());
  entered=prepare(id);
  project("reservation-api","spring-project-v1","MYSQL","PASS",10,10,entered.plusSeconds(1));
  assertEquals("UNOBSERVED",service.get(id).observation().outcome());
  project("reservation-api","spring-project-v1","H2","FAIL",3,10,entered.plusSeconds(2));
  assertEquals(3,service.submit(id,3,null,null).stepIndex());
  project("reservation-api","spring-project-v1","H2","PASS",10,10,entered.plusSeconds(3));
  assertEquals(4,service.submit(id,3,null,null).stepIndex());
  entered=prepare(id);
  // Clear earlier wrong-engine attempt from the synthetic fixture to test the new cutoff.
  db.update("DELETE FROM spring_project_attempts WHERE engine='MYSQL'");
  project("reservation-api","spring-project-v1","MYSQL","PASS",4,4,entered.plusSeconds(1));
  assertEquals(4,service.submit(id,4,null,null).stepIndex());
  project("reservation-api","spring-project-v1","MYSQL","PASS",10,10,entered.plusSeconds(2));
  assertTrue(service.get(id).sourceComparison().contains("보류"));
  String a="{\"ReservationService.java\":\"private-source\",\"ReservationController.java\":\"controller\",\"ProductRepository.java\":\"repo\"}";
  String b="{\"ProductRepository.java\":\"repo\",\"ReservationController.java\":\"controller\",\"ReservationService.java\":\"private-source\"}";
  db.update("UPDATE spring_project_attempts SET source_json=? WHERE engine='H2' AND result='PASS'",a);
  db.update("UPDATE spring_project_attempts SET source_json=? WHERE engine='MYSQL'",b);
  assertTrue(service.get(id).sourceComparison().contains("세 파일이 같습니다"));
  db.update("UPDATE spring_project_attempts SET source_json=? WHERE engine='MYSQL'",b.replace("private-source","private-source "));
  var result=service.submit(id,4,null,null);
  assertEquals(5,result.stepIndex());
  assertTrue(result.sourceComparison().contains("ReservationService.java"));
  assertFalse(result.sourceComparison().contains("ProductRepository.java"));
  assertFalse(result.sourceComparison().contains("private-source"));
  assertEquals(6,service.submit(id,5,List.of(1,2),null).stepIndex());
  entered=prepare(id);
  project("seat-cancellation","seat-v1","H2","PASS",10,10,entered.plusSeconds(1));
  assertEquals("UNOBSERVED",service.get(id).observation().outcome());
  project("seat-cancellation","seat-v1","MYSQL","PASS",10,10,entered.plusSeconds(2));
  db.update("UPDATE spring_project_attempts SET training_context=\'PROGRESSIVE\' WHERE challenge_id=\'seat-cancellation\' AND engine=\'MYSQL\'");
  assertEquals("UNOBSERVED",service.get(id).observation().outcome());
  project("seat-cancellation","seat-v1","MYSQL","PASS",10,10,entered.plusSeconds(3));
  assertEquals(7,service.submit(id,6,null,null).stepIndex());
  entered=prepare(id);
  db.update("INSERT INTO adaptive_interviews(id,case_id,node_id,title,domain,snapshot,status,accuracy,reasoning,application_score,verification,review_rating,created_at,assessed_at) VALUES(?,?,?,?,?,?,'DONE',1,1,1,1,'GOOD',?,?)",UUID.randomUUID().toString(),"s-transaction","s-transaction","면접","SPRING","{}",entered.plusSeconds(1),entered.plusSeconds(2));
  var complete=service.submit(id,7,null,null);
  assertEquals("COMPLETE",complete.status());assertEquals(8,complete.stepIndex());assertNull(complete.current());
  assertEquals("SELF_ASSESSED",complete.events().getLast().evidence().outcome());
  assertEquals(8,complete.events().stream().filter(e->e.evidence().eligible()).count());
  assertNotEquals(id,service.start().id());assertEquals(8,service.get(id).stepIndex());
  mvc.perform(get("/api/workbench/guided-learning/"+id)).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store")).andExpect(jsonPath("$.status").value("COMPLETE"));
 }
 @Test void abandonmentPreservesEvidenceAndRejectsStaleWrites(){
  var s=service.start();service.submit(s.id(),0,List.of(0,1),null);
  assertEquals("ABANDONED",service.abandon(s.id(),1).status());
  assertEquals(1,service.get(s.id()).events().size());
  assertThrows(ResponseStatusException.class,()->service.submit(s.id(),1,null,"충분히 긴 자기 설명을 입력했지만 중단 상태입니다."));
  assertNotEquals(s.id(),service.start().id());
 }
 private LocalDateTime prepare(String id){
  var t=LocalDateTime.now().minusMinutes(1);
  db.update("UPDATE guided_learning_sessions SET entered_at=? WHERE id=?",t,id);return t;
 }
 private void prediction(String unit,String rev,boolean correct,LocalDateTime at){
  db.update("INSERT INTO spring_course_attempts(unit_id,revision,choice,is_correct,created_at) VALUES(?,?,0,?,?)",unit,rev,correct,at);
 }
 private void project(String challenge,String rev,String engine,String result,int passed,int total,LocalDateTime at){
  db.update("INSERT INTO spring_project_attempts(id,challenge_id,revision,engine,source_json,result,passed,total,created_at) VALUES(?,?,?,?,?,?,?,?,?)",UUID.randomUUID().toString(),challenge,rev,engine,"{}",result,passed,total,at);
 }
}
