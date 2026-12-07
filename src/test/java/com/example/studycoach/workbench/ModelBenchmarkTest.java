package com.example.studycoach.workbench;
import com.example.studycoach.ai.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ModelBenchmarkTest {
 @Test void identicalFixedCasesAndExplicitCloudConsent()throws Exception{
  var mapper=new ObjectMapper();var search=new GroundedLearningSearch(mapper);
  var local=mock(OllamaClient.class);var gpt=mock(OpenAiGateway.class);var claude=mock(ClaudeGateway.class);var budget=mock(GlobalAiBudget.class);
  when(local.ready()).thenReturn(true);when(local.model()).thenReturn("test-local");
  when(gpt.ready()).thenReturn(true);when(gpt.model()).thenReturn("test-gpt");
  when(claude.ready()).thenReturn(true);when(claude.model()).thenReturn("test-claude");
  when(budget.status()).thenReturn(List.of(new GlobalAiBudget.Pool("LOCAL",9,0,9,0,0,0,0),new GlobalAiBudget.Pool("CLOUD",9,0,9,0,0,0,0)));
  List<ModelBenchmarkController.Fixture> fixtures;
  try(var in=new ClassPathResource("grounded-learning/counterexamples.json").getInputStream()){fixtures=mapper.readValue(in,new TypeReference<>(){});}
  var group=fixtures.stream().filter(f->f.sourceId().equals("J21-JMM")).toList();
  assertEquals(3,group.size());
  var output=mapper.writeValueAsString(Map.of("checks",group.stream().map(f->Map.of("id",f.id(),"verdict",f.expected(),"reason","test")).toList()));
  var reply=new ModelReply(output,100,30);
  when(local.explainCourseWithUsage(anyString(),anyString())).thenReturn(reply);
  when(gpt.respondWithUsage(anyString(),anyString())).thenReturn(reply);
  when(claude.respondWithUsage(anyString(),anyString())).thenReturn(reply);
  var c=new ModelBenchmarkController(mapper,search,local,gpt,claude,budget);
  assertEquals(12,c.setup().groups().size());
  assertThrows(ResponseStatusException.class,()->c.run(new ModelBenchmarkController.Request("J21-JMM","GPT",true,false)));
  verify(gpt,never()).respondWithUsage(anyString(),anyString());
  var single=c.run(new ModelBenchmarkController.Request("J21-JMM","OLLAMA",true,false));
  var reviewed=c.run(new ModelBenchmarkController.Request("J21-JMM","OLLAMA_REVIEW",true,false));
  var cloud=c.run(new ModelBenchmarkController.Request("J21-JMM","GPT_CLAUDE_REVIEW",true,true));
  assertEquals(3,single.finalScore().correct());assertEquals(3,reviewed.finalScore().correct());assertEquals(3,cloud.finalScore().correct());
  assertEquals(2,cloud.stages().size());assertEquals("test-claude",cloud.stages().getLast().model());
  var inputs=org.mockito.ArgumentCaptor.forClass(String.class);
  verify(local,times(3)).explainCourseWithUsage(anyString(),inputs.capture());
  var sent=inputs.getAllValues();assertEquals(sent.get(0),sent.get(1));
  var first=mapper.readTree(sent.getFirst());assertEquals(3,first.path("claims").size());
  for(var n:first.path("claims")){assertEquals(2,n.size());assertFalse(n.has("expected"));assertFalse(n.has("reason"));}
  assertTrue(sent.getLast().startsWith(sent.getFirst()));
  verify(gpt).respondWithUsage(anyString(),eq(sent.getFirst()));
  verify(claude).respondWithUsage(anyString(),startsWith(sent.getFirst()));
  when(local.explainCourseWithUsage(anyString(),anyString())).thenReturn(reply,new ModelReply("{}",100,5));
  var failed=c.run(new ModelBenchmarkController.Request("J21-JMM","OLLAMA_REVIEW",true,false));
  assertEquals("PARTIAL",failed.status());assertNull(failed.finalScore());assertEquals(2,failed.stages().size());
  assertEquals(3,failed.stages().getFirst().score().correct());assertNull(failed.stages().getLast().score());
 }
 @Test void malformedAndDuplicateIdsAreRejected()throws Exception{
  var mapper=new ObjectMapper();
  assertThrows(java.io.IOException.class,()->ModelBenchmarkController.parse(mapper,"{}",Set.of("a")));
  String raw=mapper.writeValueAsString(Map.of("checks",List.of(Map.of("id","a","verdict","UNCERTAIN","reason","r"),Map.of("id","a","verdict","UNCERTAIN","reason","r"))));
  assertThrows(java.io.IOException.class,()->ModelBenchmarkController.parse(mapper,raw,Set.of("a","b")));
 }
}
