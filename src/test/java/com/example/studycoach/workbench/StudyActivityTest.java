package com.example.studycoach.workbench;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest @ActiveProfiles("test") @Transactional
class StudyActivityTest {
 @Autowired StudyActivityService service;
 @Autowired JdbcTemplate db;
 @Test void conservativeIntervalsAndWeights(){
  assertEquals(15000,StudyActivityService.credit(0,15000,"PRACTICE","PRACTICE",true,true));
  assertEquals(0,StudyActivityService.credit(0,36000,"PRACTICE","PRACTICE",true,true));
  assertEquals(0,StudyActivityService.credit(0,15000,"CONCEPT","PRACTICE",true,true));
  assertEquals(0,StudyActivityService.credit(0,15000,"CONCEPT","CONCEPT",true,false));
  assertEquals(0,StudyActivityService.credit(0,15000,"IDLE","IDLE",true,true));
  var samples=List.of(new StudyActivityService.Observation("x","CONCEPT",1800,3),new StudyActivityService.Observation("x","PRACTICE",300,3));
  assertEquals(15,StudyActivityService.conceptMinutes(60,"REVISIT",false,samples));
  assertEquals(30,StudyActivityService.conceptMinutes(60,"UNOBSERVED",false,samples));
  assertEquals(20,StudyActivityService.conceptMinutes(60,"REVISIT",false,List.of()));
 }
 @Test void optInSingleSessionAndPersistedObservation(){
  var first=service.start("deep-numbers");
  service.pulse(first.id(),"CONCEPT",true);
  db.update("UPDATE study_activity_sessions SET last_at_ms=? WHERE id=?",System.currentTimeMillis()-15000,first.id());
  service.pulse(first.id(),"CONCEPT",true);
  var observation=service.observations().stream().filter(o->o.nodeId().equals("deep-numbers")&&o.kind().equals("CONCEPT")).findFirst().orElseThrow();
  assertTrue(observation.seconds()>=14);
  var second=service.start("string-value");
  assertThrows(ResponseStatusException.class,()->service.pulse(first.id(),"CONCEPT",true));
  service.stop(second.id());
  assertThrows(ResponseStatusException.class,()->service.pulse(second.id(),"CONCEPT",true));
  assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM study_activity_daily WHERE node_id='deep-numbers'",Integer.class));
 }
}
