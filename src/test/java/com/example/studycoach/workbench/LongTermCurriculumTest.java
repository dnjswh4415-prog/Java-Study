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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class LongTermCurriculumTest {
 @Autowired LongTermCurriculumService service;
 @Autowired AdaptivePathService paths;
 @Autowired JdbcTemplate jdbc;
 @Autowired MockMvc mvc;

 @Test void fullClosureAndBudgetAndReadOnlyPreview()throws Exception{
  long before=jdbc.queryForObject("SELECT COUNT(*) FROM daily_learning_plans",Long.class);
  var full=paths.fullPlan("s-transaction");
  assertTrue(full.beyondDepth().isEmpty());
  var plan=service.preview("s-transaction",7,30);
  assertEquals(full.steps().size(),plan.totalNodes());
  assertEquals(7,plan.calendar().size());
  var ids=new HashSet<String>();
  for(var day:plan.calendar()){
   assertEquals(30,day.activities().stream().mapToInt(LongTermCurriculumService.Activity::minutes).sum());
   if(day.nodeId()!=null){
    var node=full.steps().stream().filter(s->s.id().equals(day.nodeId())).findFirst().orElseThrow();
    assertTrue(node.prerequisites().stream().allMatch(p->ids.contains(p.id())));
    assertTrue(ids.add(day.nodeId()));
   }
  }
  assertEquals(plan.totalNodes()-ids.size(),plan.remainingNodes().size());
  assertEquals(before,jdbc.queryForObject("SELECT COUNT(*) FROM daily_learning_plans",Long.class).longValue());
  mvc.perform(get("/api/workbench/long-term-curriculum").param("target","s-transaction").param("days","14").param("minutes","60"))
   .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store")).andExpect(jsonPath("$.calendar.length()").value(14));
  mvc.perform(get("/api/workbench/long-term-curriculum").param("days","8")).andExpect(status().isBadRequest());
  mvc.perform(get("/api/workbench/long-term-curriculum").param("minutes","31")).andExpect(status().isBadRequest());
  mvc.perform(get("/api/workbench/long-term-curriculum").param("target","missing")).andExpect(status().isNotFound());
 }
 @Test void realFailedMysqlRecordChangesSelectedStepEvidence(){
  jdbc.update("INSERT INTO mysql_course_attempts(unit_id,revision,passed,total) VALUES('transaction','mysql84-v1',0,2)");
  var plan=service.preview("s-transaction",28,60);
  var step=plan.calendar().stream().flatMap(d->d.activities().stream())
   .filter(a->"m-transaction".equals(a.nodeId())&&a.kind().equals("CONCEPT")).findFirst().orElseThrow();
  assertTrue(step.reason().contains("REVISIT"));
 }
 @Test void deferredPrerequisiteIsSeparatedFromScheduledUnits(){
  var path=paths.fullPlan("s-transaction").steps();
  assertTrue(path.size()>1);
  var target=new AdaptivePathService.Target("s-transaction","SPRING","트랜잭션","UNOBSERVED",3);
  var plan=LongTermCurriculumService.schedule(LocalDate.of(2026,12,7),target,path.subList(1,path.size()),List.of(),Map.of(),7,60,List.of(path.getFirst()));
  assertEquals(path.size(),plan.totalNodes());
  assertEquals(1,plan.deferredNodes().size());
  assertEquals(path.getFirst().id(),plan.deferredNodes().getFirst().id());
  assertEquals(plan.totalNodes(),plan.scheduledNodes()+plan.remainingNodes().size()+plan.deferredNodes().size());
  assertTrue(plan.calendar().stream().noneMatch(d->path.getFirst().id().equals(d.nodeId())));
 }
 @Test void reviewsRespectDatesCapacityAndBacklog(){
  var start=LocalDate.of(2026,12,7);
  var path=paths.fullPlan("string-value").steps();
  var target=new AdaptivePathService.Target("string-value","JAVA","문자열","UNOBSERVED",3);
  var entries=new ArrayList<UnifiedReviewService.Entry>();
  for(int i=0;i<8;i++)entries.add(new UnifiedReviewService.Entry("RETENTION","r"+i,"복습 "+i,"#/retention/string-value",start.minusDays(1)+"T00:00:00",true,1,"기존"));
  entries.add(new UnifiedReviewService.Entry("CODING","future","미래","#/practice/1",start.plusDays(10)+"T00:00:00",false,1,"미래"));
  var plan=LongTermCurriculumService.schedule(start,target,path,entries,Map.of(),7,30);
  assertEquals(7,plan.scheduledReviewRecords());
  assertEquals(1,plan.remainingReviewRecords());
  for(var d:plan.calendar())assertEquals(1,d.activities().stream().filter(a->a.kind().equals("REVIEW")).count());
  var future=LongTermCurriculumService.schedule(start,target,path,List.of(entries.getLast()),Map.of(),14,30);
  assertTrue(future.calendar().subList(0,10).stream().flatMap(d->d.activities().stream()).noneMatch(a->a.kind().equals("REVIEW")));
  assertTrue(future.calendar().get(10).activities().stream().anyMatch(a->a.kind().equals("REVIEW")));
 }
}
