package com.example.studycoach.workbench;
import com.example.studycoach.ai.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ExpertCouncilTest{
 @Test void noCallsForSimpleOrMissingEvidenceAndBudgetedReview()throws Exception{
  var local=mock(OllamaClient.class);var gpt=mock(OpenAiGateway.class);var claude=mock(ClaudeGateway.class);var db=mock(JdbcTemplate.class);
  when(db.queryForObject(anyString(),eq(Integer.class))).thenReturn(0);
  var mapper=new ObjectMapper();var c=new ExpertCouncilController(new GroundedLearningSearch(mapper),mock(AdaptivePathService.class),local,gpt,claude,db,mapper);
  var q=new ExpertCouncilController.Question("가상 스레드",List.of(new ExpertCouncilController.Query("JAVA","virtual thread")),null,false);
  assertEquals("EVIDENCE_ONLY",c.run(new ExpertCouncilController.Run(q,"LOCAL",false)).status());verifyNoInteractions(local,gpt,claude);
  var complex=new ExpertCouncilController.Question("가상 스레드 검토",q.queries(),null,true);
  assertEquals(2,c.plan(complex).maxCalls());
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->c.run(new ExpertCouncilController.Run(complex,"LOCAL",false)));verifyNoInteractions(local,gpt,claude);
  when(local.ready()).thenReturn(true);when(local.model()).thenReturn("qwen3:4b");when(local.explainCourseWithUsage(anyString(),anyString())).thenReturn(new ModelReply("{\"explanation\":\"검토\",\"sourceIds\":[\"J21-VTHREAD\"],\"uncertainty\":\"한계\"}",100,50));
  var result=c.run(new ExpertCouncilController.Run(complex,"LOCAL",true));assertEquals("MODEL_REVIEW",result.status());assertEquals(2,result.attemptedCalls());assertEquals(3000,result.maxOutputTokens());assertEquals(100,result.stages().getFirst().inputTokens());verify(local,times(2)).explainCourseWithUsage(anyString(),anyString());verifyNoInteractions(gpt,claude);
  when(db.queryForObject(anyString(),eq(Integer.class))).thenReturn(8);assertThrows(org.springframework.web.server.ResponseStatusException.class,()->c.run(new ExpertCouncilController.Run(complex,"LOCAL",true)));
 }
}
