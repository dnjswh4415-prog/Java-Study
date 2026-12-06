package com.example.studycoach.workbench;

import com.example.studycoach.ai.OllamaClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GroundedCounterexampleTest {
 @Test void balancedCasesHaveRetrievableGroundingAndServerGrading()throws Exception{
  var mapper=new ObjectMapper();var search=new GroundedLearningSearch(mapper);
  var controller=new GroundedCounterexampleController(mapper,search);
  List<GroundedCounterexampleController.Case> cases;
  try(var in=new ClassPathResource("grounded-learning/counterexamples.json").getInputStream()){
   cases=mapper.readValue(in,new TypeReference<List<GroundedCounterexampleController.Case>>(){});
  }
  assertEquals(36,cases.size());
  for(String verdict:GroundedCounterexampleController.LABELS)
   assertEquals(12,cases.stream().filter(c->c.expected().equals(verdict)).count());
  for(var c:cases){
   var hits=search.search(c.domain(),c.question());
   assertEquals("MATCH",hits.status(),c.id());
   assertTrue(hits.sources().stream().anyMatch(s->s.id().equals(c.sourceId())),c.id());
   var grade=controller.grade(new GroundedCounterexampleController.Submission(c.id(),c.expected())).getBody();
   assertTrue(grade.correct(),c.id());assertEquals(c.reason(),grade.reason());
   for(String wrong:GroundedCounterexampleController.LABELS)
    if(!wrong.equals(c.expected()))assertFalse(controller.grade(new GroundedCounterexampleController.Submission(c.id(),wrong)).getBody().correct());
  }
  for(String domain:List.of("JAVA","SPRING","MYSQL")){
   var questions=controller.questions(domain).getBody();
   assertEquals(cases.stream().filter(c->c.domain().equals(domain)).count(),questions.size());
   var tree=mapper.valueToTree(questions);
   for(var q:tree){assertFalse(q.has("expected"));assertFalse(q.has("reason"));assertFalse(q.has("correct"));}
  }
  assertTrue(controller.questions("H2").getBody().isEmpty());
  assertEquals(400,assertThrows(ResponseStatusException.class,()->controller.questions("OTHER")).getStatusCode().value());
  assertEquals(400,assertThrows(ResponseStatusException.class,()->controller.grade(new GroundedCounterexampleController.Submission(cases.getFirst().id(),"FAKE"))).getStatusCode().value());
  assertEquals(404,assertThrows(ResponseStatusException.class,()->controller.grade(new GroundedCounterexampleController.Submission("missing","UNCERTAIN"))).getStatusCode().value());
 }
 @Test void validCitationDoesNotEstablishSemanticTruth()throws Exception{
  var mapper=new ObjectMapper();var search=new GroundedLearningSearch(mapper);var model=mock(OllamaClient.class);
  var controller=new GroundedLearningController(search,model,mapper);
  var source=search.card("J21-JMM").orElseThrow();
  String raw=mapper.writeValueAsString(Map.of("status","ANSWERED","claims",List.of(Map.of("text","volatile만으로 count++ 전체가 원자적이다.","sourceId",source.id(),"support",source.evidence())),"whyLearn","학습","practice","실험","limits","범위"));
  assertEquals(1,controller.parse(raw,List.of(source)).claims().size());
  verifyNoInteractions(model);
 }
}
