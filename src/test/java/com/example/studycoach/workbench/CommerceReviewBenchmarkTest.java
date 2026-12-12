package com.example.studycoach.workbench;
import com.example.studycoach.ai.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CommerceReviewBenchmarkTest {
 final ObjectMapper mapper=new ObjectMapper();
 final OllamaClient local=mock(OllamaClient.class);
 final OpenAiGateway gpt=mock(OpenAiGateway.class);
 final ClaudeGateway claude=mock(ClaudeGateway.class);
 final GlobalAiBudget budget=mock(GlobalAiBudget.class);
 final CommerceReviewBenchmarkController controller=new CommerceReviewBenchmarkController(mapper,local,gpt,claude,budget);
 String response()throws Exception{
  return mapper.writeValueAsString(Map.of("checks",List.of(
    Map.of("id","A","verdict","IGNORED","quote","return service.create(auth.getName(),request.items());"),
    Map.of("id","B","verdict","FORWARDED","quote","service.create(auth.getName(),request.items(),key)"),
    Map.of("id","C","verdict","INSUFFICIENT","quote","public record Request"))));
 }
 void ready(){
  when(local.ready()).thenReturn(true);when(gpt.ready()).thenReturn(true);when(claude.ready()).thenReturn(true);
  when(local.model()).thenReturn("local");when(gpt.model()).thenReturn("gpt");when(claude.model()).thenReturn("claude");
  when(budget.status()).thenReturn(List.of(new GlobalAiBudget.Pool("LOCAL",60,0,60,0,0,0,0),new GlobalAiBudget.Pool("CLOUD",12,0,12,0,0,0,0)));
 }
 @Test void noCallsWithoutConsentOrCloudPermission()throws Exception{
  ready();controller.setup();
  assertThrows(ResponseStatusException.class,()->controller.run(new CommerceReviewBenchmarkController.Request("OLLAMA",false,false)));
  assertThrows(ResponseStatusException.class,()->controller.run(new CommerceReviewBenchmarkController.Request("ALL_REVIEW",true,false)));
  verify(local,never()).explainCourseWithUsage(anyString(),anyString());verify(gpt,never()).respondWithUsage(anyString(),anyString());verify(claude,never()).respondWithUsage(anyString(),anyString());
 }
 @Test void allArmsUseSamePublicCasesAndNoAnswerLabelsInInitialPayload()throws Exception{
  ready();
  when(local.explainCourseWithUsage(anyString(),anyString())).thenReturn(new ModelReply(response(),50,20));
  when(gpt.respondWithUsage(anyString(),anyString())).thenReturn(new ModelReply(response(),60,30));
  when(claude.respondWithUsage(anyString(),anyString())).thenReturn(new ModelReply(response(),null,40));
  var report=controller.run(new CommerceReviewBenchmarkController.Request("ALL_REVIEW",true,true));
  assertEquals("COMPLETE",report.status());assertEquals(3,report.correct());assertEquals(3,report.stages().size());assertNull(report.stages().getLast().inputTokens());
  var cap=org.mockito.ArgumentCaptor.forClass(String.class);
  verify(local,times(1)).explainCourseWithUsage(anyString(),cap.capture());
  assertFalse(cap.getValue().contains("expected"));assertFalse(cap.getValue().contains("IGNORED"));
  assertEquals(3,mapper.readTree(cap.getValue()).path("cases").size());
  verify(gpt,times(1)).respondWithUsage(anyString(),contains("Previous unverified review"));
  verify(claude,times(1)).respondWithUsage(anyString(),contains("Previous unverified review"));
 }
 @Test void fabricatedQuoteStopsChainWithoutRetry()throws Exception{
  ready();when(local.explainCourseWithUsage(anyString(),anyString())).thenReturn(new ModelReply(response().replace("public record Request","made up"),null,null));
  var result=controller.run(new CommerceReviewBenchmarkController.Request("ALL_REVIEW",true,true));
  assertEquals("PARTIAL",result.status());assertNull(result.correct());assertEquals(1,result.stages().size());
  verify(gpt,never()).respondWithUsage(anyString(),anyString());verify(claude,never()).respondWithUsage(anyString(),anyString());
 }
}
