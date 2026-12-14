package com.example.studycoach.workbench;
import com.example.studycoach.ai.OllamaClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class RetentionSemanticTest{
 @Test void gatesModelOnSubmittedAnswerAndValidatesResponse()throws Exception{
  var r=mock(RetentionService.class);var m=mock(OllamaClient.class);var c=new RetentionSemanticController(r,m,new ObjectMapper());
  var pending=new RetentionService.Item(0,"x","s-ioc","SPRING","DI","RECALL","질문",null,null,null,null,null,null,null);
  when(r.session("test")).thenReturn(new RetentionService.Session("test","OPEN",List.of(pending)));
  var req=new RetentionSemanticController.Request("test",0,true);
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->c.evaluate(req));verifyNoInteractions(m);
  var answered=new RetentionService.Item(0,"x","s-ioc","SPRING","DI","RECALL","질문","학습자 답","참고 답","기준",null,null,null,null);
  when(r.session("test")).thenReturn(new RetentionService.Session("test","OPEN",List.of(answered)));
  when(m.ready()).thenReturn(true);when(m.model()).thenReturn("qwen3:4b");
  when(m.explainCourse(anyString(),anyString())).thenReturn("{\"verdict\":\"HARD\",\"correct\":\"일부\",\"missing\":\"조건\",\"next\":\"질문\"}");
  assertEquals("HARD",c.evaluate(req).getBody().assessment().verdict());verify(m).explainCourse(anyString(),contains("학습자 답"));
  verify(r,never()).rate(anyString(),anyInt(),anyString());
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->c.parse("{\"verdict\":\"100\"}"));
 }
}
