package com.example.studycoach.workbench;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class RetentionTest {
 @Autowired RetentionService service;
 @Autowired AdaptivePathService paths;
 @Autowired LearningInsightsService insights;
 @Autowired UnifiedReviewService reviews;
 @Autowired GroundedLearningSearch evidence;
 @Autowired MockMvc mvc;
 @Autowired JdbcTemplate jdbc;
 @Test void completeCoverageAndAnswerGateAndRealSchedule()throws Exception{
  assertEquals(98,service.cards().size());assertEquals(49,service.cards().stream().map(RetentionService.Card::nodeId).distinct().count());
  var session=service.start("MYSQL",2,"NEW","m-transaction");assertEquals(2,session.items().size());assertTrue(session.items().stream().allMatch(i->i.reference()==null));
  var id=session.id();
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->service.rate(id,0,"GOOD"));
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->service.answer(id,1,"wrong order"));
  var a=service.answer(id,0,"모름");assertNotNull(a.items().getFirst().reference());assertNull(a.items().get(1).reference());
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->service.answer(id,0,"overwrite"));
  service.rate(id,0,"AGAIN");
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->service.rate(id,0,"GOOD"));
  service.answer(id,1,"설명");var done=service.rate(id,1,"GOOD");assertEquals("DONE",done.status());
  var card=done.items().getFirst().cardId();assertEquals(1,service.schedules().get(card).lapses());
  assertEquals(LocalDate.now().plusDays(1),service.schedules().get(card).due());
  assertTrue(reviews.reviews().stream().anyMatch(e->e.type().equals("RETENTION")&&e.id().equals(card)));
  assertTrue(insights.dashboard().concepts().stream().anyMatch(c->c.key().equals("COURSE_mysql_transaction")&&c.status().equals("REVISIT")&&c.modes().stream().anyMatch(m->m.mode().equals("RETENTION"))));
  var step=paths.plan("s-transaction",3,true).steps().stream().filter(s->s.id().equals("m-transaction")).findFirst().orElseThrow();
  assertTrue(step.requiredBy().stream().anyMatch(r->r.reviewWeight()==2));
  assertEquals(1,service.start("MYSQL",5,"RETRY","m-transaction").items().size());
  mvc.perform(get("/api/workbench/retention")).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(98)).andExpect(jsonPath("$.cards[0].reference").doesNotExist());
 }
 @Test void onlyRatedItemsShowOriginAndTheCurrentMatchingSchedule()throws Exception{
  var session=service.start("SPRING",2,"NEW","s-ioc");
  String id=session.id();
  service.answer(id,0,"응답");
  service.rateFromModel(id,0,"HARD");
  var url="/api/workbench/retention/sessions/"+id;
  mvc.perform(get(url)).andExpect(status().isOk())
    .andExpect(jsonPath("$.items[0].ratingOrigin").value("AI_CONSERVATIVE"))
    .andExpect(jsonPath("$.items[0].currentDue").value(LocalDate.now().plusDays(1).toString()))
    .andExpect(jsonPath("$.items[1].ratingOrigin").doesNotExist())
    .andExpect(jsonPath("$.items[1].currentDue").doesNotExist())
    .andExpect(jsonPath("$.items[1].reference").doesNotExist());
  service.answer(id,1,"다른 응답");
  service.rate(id,1,"GOOD");
  var first=session.items().getFirst().cardId();
  var second=session.items().getLast().cardId();
  jdbc.update("UPDATE retention_schedule SET due_date=? WHERE card_id=?",LocalDate.of(2030,1,3),first);
  jdbc.update("UPDATE retention_schedule SET revision='other' WHERE card_id=?",second);
  mvc.perform(get(url)).andExpect(status().isOk())
    .andExpect(jsonPath("$.items[0].currentDue").value("2030-01-03"))
    .andExpect(jsonPath("$.items[1].ratingOrigin").value("SELF"))
    .andExpect(jsonPath("$.items[1].currentDue").doesNotExist());
 }
 @Test void previewAndStartedCardsAgreeAfterRatingsAndWhenDue(){
  var session=service.start("SPRING",2,"NEW","s-ioc");
  for(int pos=0;pos<2;pos++){
   service.answer(session.id(),pos,"예제");
   service.rate(session.id(),pos,pos==0?"HARD":"GOOD");
  }
  var hard=session.items().getFirst().cardId();
  var good=session.items().getLast().cardId();
  var statuses=service.catalog().cards();
  assertEquals(List.of("RETRY"),statuses.stream().filter(c->c.id().equals(hard)).findFirst().orElseThrow().eligibleModes());
  assertTrue(statuses.stream().filter(c->c.id().equals(good)).findFirst().orElseThrow().eligibleModes().isEmpty());
  assertEquals(hard,service.start("SPRING",2,"RETRY","s-ioc").items().getFirst().cardId());
  jdbc.update("UPDATE retention_schedule SET due_date=? WHERE card_id=?",LocalDate.now(),good);
  var due=service.catalog().cards().stream().filter(c->c.id().equals(good)).findFirst().orElseThrow();
  assertEquals(List.of("MIXED","DUE"),due.eligibleModes());
  for(String mode:due.eligibleModes()){
   var items=service.start("SPRING",2,mode,"s-ioc").items();
   assertEquals(List.of(good),items.stream().map(RetentionService.Item::cardId).toList());
  }
 }
 @Test void spacedScheduleAndSameDayRetry(){
  var day=LocalDate.of(2026,12,5);var empty=new RetentionService.Schedule(0,day,day,0,0);
  var s=RetentionService.advance(empty,"GOOD",day);assertEquals(day.plusDays(1),s.due());
  var same=RetentionService.advance(s,"GOOD",day);assertEquals(s.due(),same.due());assertEquals(0,same.stage());
  var later=RetentionService.advance(same,"GOOD",day.plusDays(1));assertEquals(1,later.stage());assertEquals(day.plusDays(4),later.due());
  var reset=RetentionService.advance(later,"AGAIN",day.plusDays(2));assertEquals(0,reset.stage());assertEquals(day.plusDays(3),reset.due());assertEquals(1,reset.lapses());
 }
 @Test void allUnitsHaveGroundedCards(){
  for(var t:paths.catalog().targets()){var p=paths.plan(t.id(),1,false);assertFalse(p.steps().getLast().sources().isEmpty(),t.id());}
  assertEquals("OUT_OF_SCOPE",evidence.search("MYSQL","H2 GROUP BY").status());
  assertEquals("MATCH",evidence.search("H2","H2 GROUP BY").status());
 }
}
