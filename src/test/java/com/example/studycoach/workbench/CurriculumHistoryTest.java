package com.example.studycoach.workbench;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.jdbc.core.JdbcTemplate;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest @ActiveProfiles("test") @Transactional
class CurriculumHistoryTest {
 @Autowired CurriculumHistoryService history;
 @Autowired JdbcTemplate db;
 @Autowired RetentionService retention;
 @Autowired LongTermCurriculumService planner;
 @Test void savedVersionsPreserveMarksAndPreventStaleMutations(){
  var first=history.create("deep-numbers",7,60,false);
  String today=LocalDate.now().toString();
  assertTrue(first.latest());assertEquals(1,first.version());
  assertTrue(history.mark(first.id(),today,true).markedDays().contains(today));
  assertEquals(1,history.mark(first.id(),today,true).markedDays().size());
  assertEquals(400,assertThrows(ResponseStatusException.class,()->history.mark(first.id(),LocalDate.now().plusDays(1).toString(),true)).getStatusCode().value());
  var next=history.replan(first.id(),14,45,false);
  assertEquals(first.goalId(),next.goalId());assertEquals(2,next.version());
  assertNotEquals(first.id(),next.id());assertTrue(next.markedDays().isEmpty());
  var old=history.get(first.id());assertFalse(old.latest());assertEquals(first.plan(),old.plan());assertTrue(old.markedDays().contains(today));
  assertEquals(409,assertThrows(ResponseStatusException.class,()->history.mark(first.id(),today,false)).getStatusCode().value());
  assertEquals(409,assertThrows(ResponseStatusException.class,()->history.replan(first.id(),7,60,false)).getStatusCode().value());
  assertTrue(history.history().stream().anyMatch(s->s.id().equals(next.id())));
 }
 @Test void marksAloneDoNotDeferUnobservedUnits(){
  var first=history.create("deep-numbers",7,60,false);
  var today=first.plan().calendar().getFirst();
  history.mark(first.id(),today.date(),true);
  var next=history.replan(first.id(),7,60,false);
  assertTrue(next.plan().deferredNodes().isEmpty());
  assertEquals(today.nodeId(),next.plan().calendar().getFirst().nodeId());
 }
 @Test void observedMarkedPrerequisiteCanBeDeferredButWeaknessReturns(){
  var first=history.create("string-value",7,60,false);
  String node=first.plan().calendar().getFirst().nodeId();
  assertEquals("deep-references",node);
  history.mark(first.id(),LocalDate.now().toString(),true);
  var card=retention.cards().stream().filter(c->c.nodeId().equals(node)).findFirst().orElseThrow();
  var date=LocalDate.now();String session=java.util.UUID.randomUUID().toString();
  db.update("INSERT INTO retention_sessions(id,created_at,status) VALUES(?,CURRENT_TIMESTAMP,'COMPLETED')",session);
  db.update("INSERT INTO retention_items(session_id,position,card_id,revision,answer,rating,assessed_at) VALUES(?,?,?,?,?,'GOOD',CURRENT_TIMESTAMP)",session,0,card.id(),card.revision(),"answer");
  db.update("MERGE INTO retention_schedule(card_id,revision,stage,due_date,last_review,attempts,lapses) KEY(card_id) VALUES(?,?,?,?,?,?,?)",card.id(),card.revision(),1,date.plusDays(3),date,1,0);
  var second=history.replan(first.id(),7,60,false);
  assertTrue(second.plan().deferredNodes().stream().anyMatch(n->n.id().equals(node)));
  db.update("UPDATE retention_items SET rating='AGAIN' WHERE session_id=?",session);
  db.update("UPDATE retention_schedule SET lapses=2 WHERE card_id=?",card.id());
  var third=history.replan(second.id(),7,60,false);
  assertTrue(third.plan().deferredNodes().stream().noneMatch(n->n.id().equals(node)));
  var day=third.plan().calendar().stream().filter(d->node.equals(d.nodeId())).findFirst().orElseThrow();
  assertTrue(day.activities().stream().anyMatch(a->a.reason().contains("누적 lapse")));
  assertTrue(third.plan().calendar().get(6).activities().stream().anyMatch(a->a.kind().equals("CHECKPOINT")));
  assertTrue(third.plan().calendar().stream().allMatch(d->d.activities().stream().mapToInt(LongTermCurriculumService.Activity::minutes).sum()==60));
 }
 @Test void oldSnapshotDoesNotOverwriteDailyPlans(){
  long before=db.queryForObject("SELECT COUNT(*) FROM daily_learning_plans",Long.class);
  history.create("string-value",7,30,false);
  assertEquals(before,db.queryForObject("SELECT COUNT(*) FROM daily_learning_plans",Long.class).longValue());
 }
}
