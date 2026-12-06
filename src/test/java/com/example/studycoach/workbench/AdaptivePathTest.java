package com.example.studycoach.workbench;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class AdaptivePathTest {
 private final ObjectMapper mapper=new ObjectMapper();
 private AdaptivePathService service(List<LearningInsightsService.Concept> entries)throws Exception{
  var insights=mock(LearningInsightsService.class);
  when(insights.dashboard()).thenReturn(new LearningInsightsService.Dashboard("2026-12-05T12:00:00",null,entries,List.of()));
  return new AdaptivePathService(mapper,insights,new GroundedLearningSearch(mapper),mock(RetentionService.class));
 }
 private LearningInsightsService.Concept concept(String key,String status,int priority){
  return new LearningInsightsService.Concept(key,"JAVA",key,false,0,List.of(),status,priority,new LearningInsightsService.Next("검증","/test","실제 기록"),"why","app","ai");
 }
 @Test void fullGraphAndCrossDomainPrerequisitesInCorrectOrder()throws Exception{
  var s=service(List.of());assertEquals(49,s.catalog().targets().size());
  var p=s.plan("s-transaction",6,true);var ids=p.steps().stream().map(AdaptivePathService.Step::id).toList();
  assertEquals(ids.size(),new HashSet<>(ids).size());assertEquals("s-transaction",ids.getLast());
  assertTrue(ids.indexOf("m-transaction")<ids.indexOf("s-transaction"));
  assertTrue(ids.indexOf("m-dml")<ids.indexOf("m-transaction"));
  for(var step:p.steps())for(var prereq:step.prerequisites())assertTrue(ids.indexOf(prereq.id())<ids.indexOf(step.id()));
  assertTrue(p.steps().getLast().sources().stream().anyMatch(c->c.id().equals("S62-PROXY")));
  assertEquals("UNOBSERVED",p.steps().getLast().status());
 }
 @Test void skipConfirmedDoesNotPruneWeakAncestorsOrGoal()throws Exception{
  var s=service(List.of(concept("WB_deep-invariants","MULTIPLE_MODES",4),concept("WB_deep-references","REVISIT",0),concept("COURSE_spring_ioc","MULTIPLE_MODES",4)));
  var p=s.plan("s-ioc",6,true);
  assertTrue(p.skipped().stream().anyMatch(x->x.id().equals("deep-invariants")));
  assertTrue(p.steps().stream().anyMatch(x->x.id().equals("deep-references")&&x.status().equals("REVISIT")));
  assertEquals("s-ioc",p.steps().getLast().id());
  assertTrue(s.plan("s-ioc",6,false).skipped().isEmpty());
 }
 @Test void depthBoundaryAndUnknownGoal()throws Exception{
  var s=service(List.of());var p=s.plan("s-transaction",1,true);
  assertEquals(4,p.discovered());assertFalse(p.beyondDepth().isEmpty());assertTrue(p.steps().stream().allMatch(x->x.distance()<=1));
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->s.plan("missing",3,true));
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->s.plan("s-ioc",7,true));
 }
 @Test void optionalRelationsActivateOnlyForRepeatedCurrentWeakness()throws Exception{
  var insights=mock(LearningInsightsService.class);var retention=mock(RetentionService.class);
  var c=new RetentionService.Card("test","m-locking","MYSQL","Lock","RECALL","q","a","r","v");
  var date=java.time.LocalDate.now();
  when(retention.cards()).thenReturn(List.of(c));
  when(retention.schedules()).thenReturn(Map.of("test",new RetentionService.Schedule(0,date,date,2,2)));
  when(insights.dashboard()).thenReturn(new LearningInsightsService.Dashboard("2026-12-05T12:00:00",null,List.of(concept("COURSE_mysql_locking","REVISIT",0)),List.of()));
  var s=new AdaptivePathService(mapper,insights,new GroundedLearningSearch(mapper),retention);
  assertEquals(77,s.catalog().edgeCount());
  var p=s.plan("s-transaction",1,true);
  assertTrue(p.steps().stream().anyMatch(x->x.id().equals("m-locking")&&x.requiredBy().stream().anyMatch(y->y.reason().contains("개인화 보조 관계"))));
  when(insights.dashboard()).thenReturn(new LearningInsightsService.Dashboard("2026-12-05T12:00:00",null,List.of(concept("COURSE_mysql_locking","ONE_MODE",2)),List.of()));
  assertEquals(76,s.catalog().edgeCount());
  assertFalse(s.plan("s-transaction",1,true).steps().stream().anyMatch(x->x.id().equals("m-locking")));
 }
 @Test void cyclicGraphRejected(){
  var a=new AdaptivePathService.Node("a","JAVA","A","a","#","why","app","ai","https://docs.oracle.com/",List.of(new AdaptivePathService.Edge("b","why")),List.of());
  var b=new AdaptivePathService.Node("b","JAVA","B","b","#","why","app","ai","https://docs.oracle.com/",List.of(new AdaptivePathService.Edge("a","why")),List.of());
  assertThrows(IllegalStateException.class,()->AdaptivePathService.validate(Map.of("a",a,"b",b)));
 }
}
