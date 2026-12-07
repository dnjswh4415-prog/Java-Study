package com.example.studycoach.workbench;
import com.example.studycoach.ai.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ExpertReviewAuditTest {
 @Test void structuredReviewRejectsMissingRolesInventedQuotesAndUncitedSources()throws Exception{
  var mapper=new ObjectMapper();var search=new GroundedLearningSearch(mapper);
  var card=search.card("J21-JMM").orElseThrow();var other=search.card("S62-TX").orElseThrow();
  String falseClaim="volatile만으로 count++가 원자적이다.";
  var opinion=new ExpertCouncilController.Stage("JAVA_EXPERT","OLLAMA",falseClaim,List.of(card.id()),"한계",null,null);
  var opinions=List.of(opinion);var sources=List.of(card,other);
  var finding=new LinkedHashMap<String,String>(Map.of("role",opinion.role(),"quote",falseClaim,"sourceId",card.id(),"evidenceQuote","복합 읽기·수정·쓰기가 volatile만으로 원자화되지는 않는다.","verdict","CONTRADICTED","reason","원자화되지 않는다는 요약과 모순"));
  var result=ExpertReviewAudit.parse(mapper,raw(mapper,List.of(finding)),opinions,sources);
  assertEquals("CONTRADICTED",result.getFirst().verdict());
  finding.put("verdict","SUPPORTED_BY_SUMMARY");
  // Structurally valid but wrong verdict remains a model judgment, not a factual certification.
  assertEquals("SUPPORTED_BY_SUMMARY",ExpertReviewAudit.parse(mapper,raw(mapper,List.of(finding)),opinions,sources).getFirst().verdict());
  finding.put("quote","invented");assertThrows(java.io.IOException.class,()->ExpertReviewAudit.parse(mapper,raw(mapper,List.of(finding)),opinions,sources));
  finding.put("quote",falseClaim);finding.put("evidenceQuote","invented");assertThrows(java.io.IOException.class,()->ExpertReviewAudit.parse(mapper,raw(mapper,List.of(finding)),opinions,sources));
  finding.put("sourceId",other.id());finding.put("evidenceQuote",other.evidence());assertThrows(java.io.IOException.class,()->ExpertReviewAudit.parse(mapper,raw(mapper,List.of(finding)),opinions,sources));
  assertThrows(java.io.IOException.class,()->ExpertReviewAudit.parse(mapper,raw(mapper,List.of()),opinions,sources));
 }
 @Test void structuredReviewUsesSameBudgetAndStopsOnInvalidReview()throws Exception{
  var mapper=new ObjectMapper();var local=mock(OllamaClient.class);var gpt=mock(OpenAiGateway.class);var claude=mock(ClaudeGateway.class);var db=mock(JdbcTemplate.class);
  when(db.queryForObject(anyString(),eq(Integer.class))).thenReturn(0);
  when(local.ready()).thenReturn(true);when(local.model()).thenReturn("qwen3:4b");
  var search=new GroundedLearningSearch(mapper);
  var c=new ExpertCouncilController(search,mock(AdaptivePathService.class),local,gpt,claude,db,mapper);
  var q=new ExpertCouncilController.Question("volatile",List.of(new ExpertCouncilController.Query("JAVA","volatile")),null,true,true);
  var first=new ModelReply(mapper.writeValueAsString(Map.of("explanation","volatile만으로 count++가 원자적이다.","sourceIds",List.of("J21-JMM"),"uncertainty","한계")),10,10);
  var finding=Map.of("role","JAVA_EXPERT","quote","volatile만으로 count++가 원자적이다.","sourceId","J21-JMM","evidenceQuote","복합 읽기·수정·쓰기가 volatile만으로 원자화되지는 않는다.","verdict","CONTRADICTED","reason","원자성");
  when(local.explainCourseWithUsage(anyString(),anyString())).thenReturn(first,new ModelReply(raw(mapper,List.of(finding)),20,20),first);
  var reply=c.run(new ExpertCouncilController.Run(q,"LOCAL",true,true));
  assertEquals("MODEL_REVIEW",reply.status());assertEquals(3,reply.attemptedCalls());assertEquals(1,reply.findings().size());
  verify(local,times(3)).explainCourseWithUsage(anyString(),anyString());verifyNoInteractions(gpt,claude);
  reset(local);when(local.ready()).thenReturn(true);when(local.model()).thenReturn("qwen3:4b");
  when(local.explainCourseWithUsage(anyString(),anyString())).thenReturn(first,new ModelReply(raw(mapper,List.of()),20,20));
  var partial=c.run(new ExpertCouncilController.Run(q,"LOCAL",true,true));
  assertEquals("PARTIAL",partial.status());assertEquals(2,partial.attemptedCalls());assertEquals(1,partial.stages().size());assertTrue(partial.findings().isEmpty());
  verify(local,times(2)).explainCourseWithUsage(anyString(),anyString());
 }
 private String raw(ObjectMapper m,List<?> findings)throws Exception{return m.writeValueAsString(Map.of("explanation","검토","sourceIds",List.of("J21-JMM"),"uncertainty","한계","findings",findings));}
}
