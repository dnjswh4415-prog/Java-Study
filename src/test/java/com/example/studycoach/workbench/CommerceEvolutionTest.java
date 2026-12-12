package com.example.studycoach.workbench;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
@SpringBootTest @ActiveProfiles("test") @Transactional
class CommerceEvolutionTest {
 @Autowired JdbcTemplate db;
 @Autowired ObjectMapper mapper;
 @Autowired LearningOutcomeService outcomes;
 @Autowired CommerceReviewService reviews;
 @Test void cumulativeEvidenceRequiresBothEnginesAndChangedSource()throws Exception{
  var runner=mock(CommerceEvolutionRunner.class);
  var controller=new CommerceEvolutionController(runner,db,mapper);
  var a=Map.of("A.java","class A {}");var changed=Map.of("A.java","class A {int a;}");
  String rev=CommerceEvolutionRunner.REVISION;
  java.util.function.BiFunction<Integer,String,CommerceEvolutionRunner.Run> pass=(stage,engine)->new CommerceEvolutionRunner.Run("PASS",CommerceEvolutionRunner.total(stage),CommerceEvolutionRunner.total(stage),List.of());
  when(runner.run(anyInt(),anyString(),anyMap())).thenAnswer(i->pass.apply(i.getArgument(0),i.getArgument(1)));
  assertThrows(ResponseStatusException.class,()->controller.run(new CommerceEvolutionController.Submission(1,rev,"MYSQL",null,a)));
  assertThrows(ResponseStatusException.class,()->controller.run(new CommerceEvolutionController.Submission(2,rev,"H2","missing",changed)));
  var h=controller.run(new CommerceEvolutionController.Submission(1,rev,"H2",null,a)).getBody();
  assertNotNull(h.id());
  assertThrows(ResponseStatusException.class,()->controller.run(new CommerceEvolutionController.Submission(1,rev,"MYSQL",null,changed)));
  var m=controller.run(new CommerceEvolutionController.Submission(1,rev,"MYSQL",null,a)).getBody();
  assertEquals(h.sourceHash(),m.sourceHash());
  assertThrows(ResponseStatusException.class,()->controller.run(new CommerceEvolutionController.Submission(2,rev,"H2",m.id(),a)));
  var next=controller.run(new CommerceEvolutionController.Submission(2,rev,"H2",m.id(),changed)).getBody();
  assertEquals(changed,controller.detail(next.id()).getBody().files());
  assertThrows(ResponseStatusException.class,()->controller.run(new CommerceEvolutionController.Submission(3,rev,"H2",m.id(),changed)));
  assertTrue(outcomes.compare(7).modes().stream().anyMatch(v->v.mode().equals("EVOLUTION_MYSQL")&&v.recentAttempts()>=1));
  when(runner.run(2,"H2",changed)).thenReturn(new CommerceEvolutionRunner.Run("EXECUTION_ERROR",0,0,List.of()));
  assertNull(controller.run(new CommerceEvolutionController.Submission(2,rev,"H2",m.id(),changed)).getBody().id());
 }
 @Test void v4UsesExistingV3CheckpointAndPreservesPriorRecords()throws Exception{
  var runner=mock(CommerceEvolutionRunner.class);
  var controller=new CommerceEvolutionController(runner,db,mapper);
  when(runner.run(anyInt(),anyString(),anyMap())).thenAnswer(i->{int stage=i.getArgument(0);return new CommerceEvolutionRunner.Run("PASS",CommerceEvolutionRunner.total(stage),CommerceEvolutionRunner.total(stage),CommerceEvolutionRunner.cases(stage).stream().map(id->new CommerceEvolutionRunner.CaseResult(id,"PASS")).toList());});
  String rev=CommerceEvolutionRunner.REVISION,base=null;
  for(int stage=1;stage<=3;stage++){
   var files=Map.of("A.java","class A { int v"+stage+"; }");
   controller.run(new CommerceEvolutionController.Submission(stage,rev,"H2",base,files));
   base=controller.run(new CommerceEvolutionController.Submission(stage,rev,"MYSQL",base,files)).getBody().id();
  }
  final String previous=base;var files=Map.of("A.java","class A {int v4;}");
  String r4=CommerceEvolutionRunner.V4_REVISION;
  assertThrows(ResponseStatusException.class,()->controller.run(new CommerceEvolutionController.Submission(4,rev,"H2",previous,files)));
  assertThrows(ResponseStatusException.class,()->controller.run(new CommerceEvolutionController.Submission(4,r4,"MYSQL",previous,files)));
  assertThrows(ResponseStatusException.class,()->controller.run(new CommerceEvolutionController.Submission(4,r4,"H2",previous,Map.of("A.java","class A { int v3; }"))));
  var h=controller.run(new CommerceEvolutionController.Submission(4,r4,"H2",previous,files)).getBody();
  assertThrows(ResponseStatusException.class,()->controller.run(new CommerceEvolutionController.Submission(4,r4,"MYSQL",previous,Map.of("A.java","changed"))));
  var m=controller.run(new CommerceEvolutionController.Submission(4,r4,"MYSQL",previous,files)).getBody();
  assertEquals(h.sourceHash(),m.sourceHash());
  assertEquals(files,controller.detail(m.id()).getBody().files());
  assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM commerce_evolution_attempts WHERE id=?",Integer.class,previous));
  assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM commerce_evolution_v4_attempts WHERE id=?",Integer.class,m.id()));
  assertTrue(outcomes.compare(7).modes().stream().anyMatch(v->v.mode().equals("EVOLUTION_MYSQL")&&v.recentItems()>=4));
 }
 @Test void reviewUsesStoredCaseEvidenceAndPassResolvesRecommendation()throws Exception{
  var runner=mock(CommerceEvolutionRunner.class);var controller=new CommerceEvolutionController(runner,db,mapper);
  String rev=CommerceEvolutionRunner.REVISION;
  String target=CommerceEvolutionRunner.cases(1).getFirst();
  var fail=new CommerceEvolutionRunner.Run("FAIL",4,5,CommerceEvolutionRunner.cases(1).stream().map(id->new CommerceEvolutionRunner.CaseResult(id,id.equals(target)?"FAIL":"PASS")).toList());
  var pass=new CommerceEvolutionRunner.Run("PASS",5,5,CommerceEvolutionRunner.cases(1).stream().map(id->new CommerceEvolutionRunner.CaseResult(id,"PASS")).toList());
  when(runner.run(anyInt(),anyString(),anyMap())).thenReturn(fail);
  var a=Map.of("A.java","class A { int a; }");var b=Map.of("A.java","class A { int b; }");
  var old=controller.run(new CommerceEvolutionController.Submission(1,rev,"H2",null,a)).getBody();
  db.update("UPDATE commerce_evolution_attempts SET created_at=? WHERE id=?",java.time.LocalDateTime.now().minusMinutes(3),old.id());
  controller.run(new CommerceEvolutionController.Submission(1,rev,"H2",null,a));
  assertTrue(reviews.recommendations().stream().noneMatch(v->v.caseId().equals(target)&&v.engine().equals("H2")));
  var second=controller.run(new CommerceEvolutionController.Submission(1,rev,"H2",null,b)).getBody();
  assertTrue(reviews.recommendations().stream().anyMatch(v->v.caseId().equals(target)&&v.engine().equals("H2")&&v.distinctFailedSources()==2));
  db.update("UPDATE commerce_evolution_attempts SET created_at=? WHERE id=?",java.time.LocalDateTime.now().minusMinutes(1),second.id());
  when(runner.run(anyInt(),anyString(),anyMap())).thenReturn(pass);
  var success=controller.run(new CommerceEvolutionController.Submission(1,rev,"H2",null,b)).getBody();
  db.update("UPDATE commerce_evolution_attempts SET created_at=? WHERE id=?",java.time.LocalDateTime.now().plusSeconds(1),success.id());
  assertTrue(reviews.recommendations().stream().noneMatch(v->v.caseId().equals(target)&&v.engine().equals("H2")));
 }
 @Test void v5RequiresV4MysqlAndIdenticalH2Source()throws Exception{
  var runner=mock(CommerceEvolutionRunner.class);var controller=new CommerceEvolutionController(runner,db,mapper);
  when(runner.run(anyInt(),anyString(),anyMap())).thenAnswer(i->{int stage=i.getArgument(0);return new CommerceEvolutionRunner.Run("PASS",CommerceEvolutionRunner.total(stage),CommerceEvolutionRunner.total(stage),CommerceEvolutionRunner.cases(stage).stream().map(id->new CommerceEvolutionRunner.CaseResult(id,"PASS")).toList());});
  String base=null;
  for(int stage=1;stage<=4;stage++){
   var files=Map.of("A.java","class A {int v"+stage+";}");
   String rev=CommerceEvolutionRunner.revision(stage);
   controller.run(new CommerceEvolutionController.Submission(stage,rev,"H2",base,files));
   base=controller.run(new CommerceEvolutionController.Submission(stage,rev,"MYSQL",base,files)).getBody().id();
  }
  final String prior=base;String rev=CommerceEvolutionRunner.V5_REVISION;
  var files=Map.of("A.java","class A {int v5;}");
  assertThrows(ResponseStatusException.class,()->controller.run(new CommerceEvolutionController.Submission(5,rev,"MYSQL",prior,files)));
  assertThrows(ResponseStatusException.class,()->controller.run(new CommerceEvolutionController.Submission(5,rev,"H2",prior,Map.of("A.java","class A {int v4;}"))));
  var h=controller.run(new CommerceEvolutionController.Submission(5,rev,"H2",prior,files)).getBody();
  assertThrows(ResponseStatusException.class,()->controller.run(new CommerceEvolutionController.Submission(5,rev,"MYSQL",prior,Map.of("A.java","changed"))));
  var m=controller.run(new CommerceEvolutionController.Submission(5,rev,"MYSQL",prior,files)).getBody();
  assertEquals(h.sourceHash(),m.sourceHash());assertEquals(files,controller.detail(m.id()).getBody().files());
  assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM commerce_evolution_v4_attempts WHERE id=?",Integer.class,prior));
  assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM commerce_evolution_v5_attempts WHERE id=?",Integer.class,m.id()));
  assertTrue(outcomes.compare(7).modes().stream().anyMatch(v->v.mode().equals("EVOLUTION_MYSQL")&&v.recentItems()>=5));
 }
 @Test void rejectsUnsafeFileNamesAndIncompleteCaseOutput(){
  assertThrows(ResponseStatusException.class,()->CommerceEvolutionRunner.validate(Map.of("../A.java","class A{}")));
  assertThrows(ResponseStatusException.class,()->CommerceEvolutionRunner.parse(1,"RESULT|PASS|5|5"));
  assertThrows(ResponseStatusException.class,()->CommerceEvolutionRunner.parse(1,"RESULT|PASS|5|5\nCASE|fake|PASS"));
  assertEquals(0,CommerceEvolutionRunner.parse(1,"RESULT|BUILD_ERROR|0|0").total());
  var a=new LinkedHashMap<String,String>();a.put("A.java","a");a.put("B.java","b");
  var b=new LinkedHashMap<String,String>();b.put("B.java","b");b.put("A.java","a");
  assertEquals(CommerceEvolutionRunner.hash(a),CommerceEvolutionRunner.hash(b));
  b.put("A.java","changed");assertNotEquals(CommerceEvolutionRunner.hash(a),CommerceEvolutionRunner.hash(b));
 }
}
