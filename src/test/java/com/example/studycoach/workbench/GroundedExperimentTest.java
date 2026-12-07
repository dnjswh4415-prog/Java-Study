package com.example.studycoach.workbench;

import com.example.studycoach.ai.OllamaClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GroundedExperimentTest {
 @Test void allFixedExamplesMatchOnJava21() {
  assertEquals(21,Runtime.version().feature(),"CI must run on Java 21");
  assertEquals(8,GroundedExperiment.IDS.size());
  for(String id:GroundedExperiment.IDS){
   var result=GroundedExperiment.run(id);
   assertEquals(id,result.sourceId());
   assertEquals("PASS",result.status(),id);
   assertEquals(result.expected(),result.actual(),id);
   assertFalse(result.limits().isBlank());
  }
 }
 @Test void controllerUsesOnlyRegisteredJavaCardsAndNeverCallsModel()throws Exception{
  var mapper=new ObjectMapper();
  var model=mock(OllamaClient.class);
  var search=new GroundedLearningSearch(mapper);
  var controller=new GroundedLearningController(search,model,mapper);
  var expected=new java.util.HashSet<>(GroundedExperiment.IDS);expected.addAll(GroundedSpringExperiment.IDS);
  assertEquals(expected,controller.experiments().getBody());
  for(String id:GroundedSpringExperiment.IDS){
   assertEquals("SPRING",search.card(id).orElseThrow().domain());
   var observed=controller.experiment(id).getBody();
   assertEquals("PASS",observed.status(),id);
   assertEquals(observed.expected(),observed.actual(),id);
   assertTrue(observed.limits().contains("임시 H2"));
  }
  for(String id:GroundedExperiment.IDS){
   assertEquals("JAVA",search.card(id).orElseThrow().domain());
   assertEquals("PASS",controller.experiment(id).getBody().status());
  }
  for(String id:java.util.List.of("M84-COUNT","S62-DI","not-registered","J21-HASH")){
   assertEquals(404,assertThrows(ResponseStatusException.class,()->controller.experiment(id)).getStatusCode().value());
  }
  verifyNoInteractions(model);
 }
 @Test void unknownExperimentCannotBeExecuted(){
  assertThrows(IllegalArgumentException.class,()->GroundedExperiment.run("unknown"));
 }
}
