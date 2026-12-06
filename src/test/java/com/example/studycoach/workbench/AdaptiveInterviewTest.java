package com.example.studycoach.workbench;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest @ActiveProfiles("test") @Transactional
class AdaptiveInterviewTest{
 @Autowired AdaptiveInterviewService service;@Autowired UnifiedReviewService reviews;@Autowired JdbcTemplate db;
 @Test void twoAnswersBeforeReferencesAndReviewRecords(){
  assertEquals(55,service.bank().size());assertEquals(49,service.bank().stream().map(AdaptiveInterviewService.Case::nodeId).distinct().count());
  var s=service.start("PROJECT","project-payment");assertEquals("QUESTION",s.status());assertNull(s.reference());assertTrue(s.sources().isEmpty());assertNull(s.followup());
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->service.followup(s.id(),"out of order","not current"));
  var f=service.answer(s.id(),"외부 결제는 DB와 별개","HIGH");assertEquals("FOLLOWUP",f.status());assertNotNull(f.followup());assertNull(f.reference());assertNull(f.followupReference());
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->service.answer(s.id(),"duplicate","LOW"));
  var r=service.followup(s.id(),"금액 검증",f.followup());assertEquals("REVIEW",r.status());assertNotNull(r.reference());assertFalse(r.sources().isEmpty());
  var done=service.assess(s.id(),1,1,1,0);assertEquals("DONE",done.status());assertEquals("HARD",done.rating());
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->service.assess(s.id(),2,2,2,2));
  assertEquals(LocalDate.now().plusDays(1),db.queryForObject("SELECT due_date FROM adaptive_interview_reviews WHERE case_id='project-payment'",LocalDate.class));
  assertTrue(reviews.reviews().stream().anyMatch(e->e.type().equals("INTERVIEW")&&e.id().equals("project-payment")));
 }
 @Test void generatedQuestionOnlyReplacesUnansweredFollowup(){
  var s=service.start("JAVA","deep-numbers");assertFalse(service.replaceFollowup(s.id(),"new","ref"));var old=service.answer(s.id(),"설명","HIGH").followup();assertTrue(service.replaceFollowup(s.id(),"새 질문","새 참고"));assertEquals("새 질문",service.session(s.id()).followup());assertNull(service.session(s.id()).followupReference());assertThrows(org.springframework.web.server.ResponseStatusException.class,()->service.followup(s.id(),"이전 답",old));service.followup(s.id(),"답","새 질문");assertFalse(service.replaceFollowup(s.id(),"late","late"));assertEquals("새 참고",service.session(s.id()).followupReference());
 }
 @Test void followupAdaptsToConfidenceAndEarlySuccessDoesNotDelay(){
  var a=service.start("JAVA","deep-numbers");var b=service.start("JAVA","deep-numbers");
  assertNotEquals(service.answer(a.id(),"모름","LOW").followup(),service.answer(b.id(),"설명","HIGH").followup());
  service.followup(a.id(),"모름",service.session(a.id()).followup());service.assess(a.id(),0,0,0,0);
  service.followup(b.id(),"설명",service.session(b.id()).followup());service.assess(b.id(),2,2,2,2);
  assertEquals(LocalDate.now().plusDays(1),db.queryForObject("SELECT due_date FROM adaptive_interview_reviews WHERE case_id='deep-numbers'",LocalDate.class));
 }
}
