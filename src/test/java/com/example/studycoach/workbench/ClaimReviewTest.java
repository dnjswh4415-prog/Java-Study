package com.example.studycoach.workbench;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.studycoach.ai.OllamaClient;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ClaimReviewTest {
 @Test void validatesSourceBeforeOptionalReviewAndTreatsVerdictAsUnverified()throws Exception{
  var mapper=new ObjectMapper();var search=new GroundedLearningSearch(mapper);var model=mock(OllamaClient.class);
  var controller=new GroundedLearningController(search,model,mapper);
  var source=search.search("MYSQL","EXPLAIN possible_keys").sources().getFirst();
  assertEquals("M84-EXPLAIN",source.id());
  var bogus=new GroundedLearningController.CheckInput("주장","FAKE",source.evidence());
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->controller.checkClaims(new GroundedLearningController.CheckRequest("MYSQL","EXPLAIN possible_keys","grounded-v3",List.of(bogus),true)));
  verifyNoInteractions(model);
  when(model.ready()).thenReturn(true);when(model.model()).thenReturn("qwen3:4b");
  when(model.explainCourse(anyString(),anyString())).thenReturn("{\"checks\":[{\"verdict\":\"UNCERTAIN\",\"reason\":\"실행 시간은 확인되지 않음\"}]}");
  var valid=new GroundedLearningController.CheckInput("실행 시간이 확정된다",source.id(),source.evidence());
  var result=controller.checkClaims(new GroundedLearningController.CheckRequest("MYSQL","EXPLAIN possible_keys","grounded-v3",List.of(valid),true)).getBody();
  assertEquals("UNCERTAIN",result.checks().getFirst().verdict());assertTrue(result.notice().contains("인증이 아니"));
  verify(model).explainCourse(anyString(),contains(source.id()));
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->controller.parseReview("{\"checks\":[{\"verdict\":\"TRUE\",\"reason\":\"x\"}]}",1));
 }
}
