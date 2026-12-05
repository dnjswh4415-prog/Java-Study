package com.example.studycoach.workbench;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest @ActiveProfiles("test") @Transactional
class AdaptiveAssessmentTest{
 @Autowired RetentionService retention;@Autowired RetentionAssessmentStore store;@Autowired AdaptivePathService paths;@Autowired JdbcTemplate db;
 @Test void conservativeAssessmentAuditedAndNoAutomaticMastery()throws Exception{
  var s=retention.start("JAVA",1,"NEW","deep-numbers");retention.answer(s.id(),0,"모름");
  var a=new RetentionSemanticController.Assessment("AGAIN","없음","부족","재시험");
  var result=store.apply(s.id(),0,"test",a);assertEquals("DONE",result.status());
  assertEquals("AI_CONSERVATIVE",db.queryForObject("SELECT rating_origin FROM retention_items WHERE session_id=?",String.class,s.id()));
  assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM retention_ai_assessments WHERE session_id=?",Integer.class,s.id()));
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->store.apply(s.id(),0,"test",new RetentionSemanticController.Assessment("GOOD","ok","none","next")));
 }
 @Test void personalEdgeCanBeRemovedAndCyclesRejected(){
  paths.adopt("deep-numbers","m-select","직접 확인한 학습 순서 예시");
  assertTrue(paths.plan("deep-numbers",1,false).steps().stream().anyMatch(x->x.id().equals("m-select")));
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->paths.adopt("m-select","deep-numbers","순환 관계 테스트"));
  paths.removePersonal("deep-numbers","m-select");assertFalse(paths.plan("deep-numbers",1,false).steps().stream().anyMatch(x->x.id().equals("m-select")));
 }
}
