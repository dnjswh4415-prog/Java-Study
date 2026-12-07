package com.example.studycoach.workbench;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest @ActiveProfiles("test") @Transactional
class DailyLearningTest{
 @Autowired DailyLearningService service;
 @Test void planIsStableAndMarksAreIndependent(){
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->service.create(35,null));
  var p=service.create(60,"deep-numbers");assertEquals(4,p.steps().size());assertEquals(60,p.steps().stream().mapToInt(DailyLearningService.Step::minutes).sum());
  assertEquals(p,service.create(90,"s-ioc"));
  assertEquals("#/interview/deep-numbers",p.steps().getLast().href());
  var stale=assertThrows(org.springframework.web.server.ResponseStatusException.class,()->service.mark("concept",true,java.time.LocalDate.now().minusDays(1).toString()));
  assertEquals(409,stale.getStatusCode().value());assertTrue(service.dashboard().marks().isEmpty());
  service.mark("concept",true,p.day());service.mark("concept",true);assertEquals(java.util.List.of("concept"),service.dashboard().marks());
  service.mark("concept",false);assertTrue(service.dashboard().marks().isEmpty());
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->service.mark("fake",true));
 }
}
