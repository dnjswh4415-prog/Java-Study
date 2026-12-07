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
 @Test void oldSnapshotDoesNotOverwriteDailyPlans(){
  long before=db.queryForObject("SELECT COUNT(*) FROM daily_learning_plans",Long.class);
  history.create("string-value",7,30,false);
  assertEquals(before,db.queryForObject("SELECT COUNT(*) FROM daily_learning_plans",Long.class).longValue());
 }
}
