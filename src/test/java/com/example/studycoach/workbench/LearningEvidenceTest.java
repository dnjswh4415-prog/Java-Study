package com.example.studycoach.workbench;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest @ActiveProfiles("test") @Transactional
class LearningEvidenceTest {
 @Autowired LearningEvidenceService service;
 @Autowired RetentionService retention;
 @Autowired JdbcTemplate db;
 @Test void durationBoundaries(){
  assertNull(LearningEvidenceService.band(Duration.ofHours(23)));
  assertEquals("24H_TO_7D",LearningEvidenceService.band(Duration.ofHours(24)));
  assertEquals("7D_TO_30D",LearningEvidenceService.band(Duration.ofDays(7)));
  assertEquals("30D_PLUS",LearningEvidenceService.band(Duration.ofDays(30)));
 }
 @Test void actualIntervalsExcludeAiAndRetakesAndUseCurrentVersion(){
  var now=LocalDateTime.now().minusMinutes(1);
  var cards=retention.cards();
  recall(cards.get(0),now.minusHours(25),"GOOD","SELF");recall(cards.get(0),now,"AGAIN","SELF");
  recall(cards.get(1),now.minusDays(8),"GOOD","SELF");recall(cards.get(1),now,"GOOD","SELF");
  recall(cards.get(2),now.minusDays(31),"GOOD","SELF");recall(cards.get(2),now,"GOOD","SELF");
  recall(cards.get(3),now.minusDays(8),"GOOD","SELF");recall(cards.get(3),now,"AGAIN","AI_CONSERVATIVE");
  exam("refund","transfer-v1",1,6,"NO_AI_REPORTED",20,now.minusMinutes(2));
  exam("refund","transfer-v1",6,6,"AI_REPORTED",5,now);
  exam("inventory-batch","obsolete",6,6,"AI_REPORTED",10,now);
  exam("event-replay","transfer-v1",5,5,"UNKNOWN",null,now);
  var q=db.queryForObject("SELECT MIN(question_id) FROM question_meta WHERE track='PRACTICE'",Long.class);
  for(int i=0;i<2;i++)db.update("INSERT INTO attempts(question_id,selected_choice,is_correct,created_at) VALUES(?,1,FALSE,?)",q,now);
  var report=service.report(7);
  assertEquals(3,report.delayedRecall().size());
  assertEquals(1,report.delayedRecall().get(0).cards());assertEquals(0,report.delayedRecall().get(0).good());
  assertEquals(1,report.delayedRecall().get(1).cards());assertEquals(1,report.delayedRecall().get(1).good());
  assertEquals(1,report.delayedRecall().get(2).cards());
  var noAi=report.assistance().get(0);assertEquals(1,noAi.firstAttempts());assertEquals(0,noAi.passed());assertEquals(20,noAi.reportedMinutes());
  assertEquals(0,report.assistance().get(1).firstAttempts());
  assertEquals(1,report.assistance().get(2).firstAttempts());assertNull(report.assistance().get(2).reportedMinutes());
  assertTrue(report.mistakes().stream().anyMatch(m->m.questionId()==q&&m.incorrect()>=2));
 }
 private void recall(RetentionService.Card card,LocalDateTime time,String rating,String origin){
  var id=UUID.randomUUID().toString();
  db.update("INSERT INTO retention_sessions(id,created_at,status) VALUES(?,?,'DONE')",id,time);
  db.update("INSERT INTO retention_items(session_id,position,card_id,revision,answer,rating,rating_origin,assessed_at) VALUES(?,0,?,?,'answer',?,?,?)",id,card.id(),card.revision(),rating,origin,time);
 }
 private void exam(String task,String rev,int passed,int total,String assistance,Integer minutes,LocalDateTime time){
  db.update("INSERT INTO blank_exam_attempts(id,task_id,revision,source_code,passed,total,feedback,assistance,reported_minutes,created_at) VALUES(?,?,?,'code',?,?,'feedback',?,?,?)",UUID.randomUUID().toString(),task,rev,passed,total,assistance,minutes,time);
 }
}
