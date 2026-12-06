package com.example.studycoach.workbench;
import com.example.studycoach.ai.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class AdaptiveInterviewAiTest{
 @Test void preventsEarlyReviewAndValidatesEvidence()throws Exception{
  var service=mock(AdaptiveInterviewService.class);var db=mock(JdbcTemplate.class);var local=mock(OllamaClient.class);var gpt=mock(OpenAiGateway.class);var claude=mock(ClaudeGateway.class);
  var pending=mock(AdaptiveInterviewService.Session.class);when(pending.status()).thenReturn("QUESTION");when(service.session("id")).thenReturn(pending);
  var c=new AdaptiveInterviewAiController(service,db,new ObjectMapper(),local,gpt,claude);
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->c.review("id",new AdaptiveInterviewAiController.Request("LOCAL",true)));verifyNoInteractions(local,gpt,claude,db);
  var sources=new GroundedLearningSearch(new ObjectMapper()).search("JAVA","virtual thread").sources();
  String id=sources.getFirst().id();
  String json="{\"accuracy\":\"정확\",\"reasoning\":\"원리\",\"application\":\"실무\",\"verification\":\"검증\",\"nextQuestion\":\"질문\",\"sourceIds\":[\""+id+"\"],\"uncertainty\":\"한계\"}";
  assertEquals(30,c.parse("OLLAMA",new ModelReply(json,30,20),sources).inputTokens());
  assertThrows(java.io.IOException.class,()->c.parse("OLLAMA",new ModelReply(json.replace(id,"FAKE"),30,20),sources));
 }
}
