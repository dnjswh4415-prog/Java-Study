package com.example.studycoach.workbench;
import com.example.studycoach.ai.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class SpringProjectCoachTest{
 @Test void trustsOnlySavedEvidenceAndDisablesTransferCoach()throws Exception{
  var projects=mock(SpringProjectController.class);var model=mock(OllamaClient.class);var mapper=new ObjectMapper();var coach=new SpringProjectCoachController(projects,model,mapper);
  var c=mapper.readValue(getClass().getResourceAsStream("/spring-project/challenge.json"),SpringProjectController.Challenge.class);
  var e=mapper.readValue(getClass().getResourceAsStream("/spring-project/seat-cancellation.json"),SpringProjectController.Challenge.class);
  when(projects.challenge(c.id())).thenReturn(c);when(projects.challenge(e.id())).thenReturn(e);
  var cases=SpringProjectRunner.CHECKS.get(c.id()).stream().map(x->new SpringProjectRunner.CaseResult(x.id(),x.label(),"PASS",x.hint())).toList();
  when(projects.detail("exam")).thenReturn(new SpringProjectController.Detail(e.revision(),Map.of(),e.id(),"MYSQL","PASS",10,10,cases));
  var bundle=mapper.readValue(getClass().getResourceAsStream("/spring-project/bundle-reservation.json"),SpringProjectController.Challenge.class);
  when(projects.challenge(bundle.id())).thenReturn(bundle);
  when(projects.detail("bundle")).thenReturn(new SpringProjectController.Detail(bundle.revision(),Map.of(),bundle.id(),"H2","PASS",12,12,List.of()));
  var blocked=assertThrows(org.springframework.web.server.ResponseStatusException.class,()->coach.review("bundle",new SpringProjectCoachController.Consent(true,"")));
  assertTrue(blocked.getReason().contains("독립 응용 시험"));
  when(projects.detail("legacy")).thenReturn(new SpringProjectController.Detail(c.revision(),Map.of(),c.id(),"MYSQL","PASS",10,10,List.of()));
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->coach.review("exam",new SpringProjectCoachController.Consent(true,"")));
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->coach.review("legacy",new SpringProjectCoachController.Consent(true,"")));verifyNoInteractions(model);
  when(projects.detail("real")).thenReturn(new SpringProjectController.Detail(c.revision(),Map.of("ReservationService.java","saved source"),c.id(),"MYSQL","PASS",10,10,cases));
  when(model.ready()).thenReturn(true);when(model.model()).thenReturn("qwen3:4b");
  var fields=new LinkedHashMap<String,String>();for(String key:List.of("observation","reason","whyLearn","whyUse","backend","aiEra","nextStep","transferQuestion","limits"))fields.put(key,"설명");
  when(model.explainCourseWithUsage(anyString(),anyString())).thenReturn(new ModelReply(mapper.writeValueAsString(fields),100,50));
  assertEquals("MYSQL",coach.review("real",new SpringProjectCoachController.Consent(true,"왜?")).engine());verify(model).explainCourseWithUsage(anyString(),argThat(s->s.contains("saved source")&&s.contains("serverObservation")&&s.contains("MYSQL")));
 }
}
