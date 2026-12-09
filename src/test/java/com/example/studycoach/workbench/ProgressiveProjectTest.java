package com.example.studycoach.workbench;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest @ActiveProfiles("test") @Transactional
class ProgressiveProjectTest {
 @Autowired ProgressiveProjectService service;
 @Autowired JdbcTemplate db;
 @Autowired ObjectMapper mapper;
 @Test void sequentialCheckpointsRequireFullCurrentVersionAndExactSourceAcrossEngines() throws Exception {
  var s=service.start();String id=s.id();
  assertEquals(id,service.start().id());assertEquals(0,s.stage());
  var v1=files("v1");var changed=files("v1 revised");var v2=files("v2");
  var t=entry(id);
  String old=attempt("reservation-api","spring-project-v1","H2",10,10,v1,t.minusDays(1));
  String wrongRev=attempt("reservation-api","obsolete","H2",10,10,v1,t.plusSeconds(1));
  String partial=attempt("reservation-api","spring-project-v1","H2",4,4,v1,t.plusSeconds(2));
  String failure=attempt("reservation-api","spring-project-v1","H2",8,10,v1,t.plusSeconds(3));
  for(String a:List.of(old,wrongRev,partial,failure))assertThrows(ResponseStatusException.class,()->service.accept(id,0,0,a,false));
  String first=attempt("reservation-api","spring-project-v1","H2",10,10,v1,t.plusSeconds(4));
  var mysql=service.accept(id,0,0,first,false);assertEquals(1,mysql.stage());assertEquals(first,mysql.baseline().attemptId());
  assertTrue(mysql.href().endsWith("/"+first));
  t=entry(id);
  String mismatch=attempt("reservation-api","spring-project-v1","MYSQL",10,10,changed,t.plusSeconds(1));
  assertThrows(ResponseStatusException.class,()->service.accept(id,1,mysql.checkpoint(),mismatch,false));
  assertTrue(service.get(id).candidates().stream().anyMatch(c->c.attemptId().equals(mismatch)&&!c.sameCode()));
  String updated=attempt("reservation-api","spring-project-v1","H2",10,10,changed,t.plusSeconds(2));
  var rebased=service.accept(id,1,mysql.checkpoint(),updated,true);
  assertEquals(1,rebased.stage());assertEquals(updated,rebased.baseline().attemptId());
  assertThrows(ResponseStatusException.class,()->service.accept(id,1,mysql.checkpoint(),mismatch,false));
  t=entry(id);
  // A later explicit MySQL submission is required for the refreshed baseline.
  String matched=attempt("reservation-api","spring-project-v1","MYSQL",10,10,changed,t.plusSeconds(3));
  var evolution=service.accept(id,1,rebased.checkpoint(),matched,false);
  assertEquals(2,evolution.stage());assertTrue(evolution.href().contains("seat-cancellation/H2/"+matched));
  t=entry(id);
  String unchanged=attempt("seat-cancellation","seat-v1","H2",10,10,changed,t.plusSeconds(1));
  assertThrows(ResponseStatusException.class,()->service.accept(id,2,evolution.checkpoint(),unchanged,false));
  String next=attempt("seat-cancellation","seat-v1","H2",10,10,v2,t.plusSeconds(2));
  var finalStage=service.accept(id,2,evolution.checkpoint(),next,false);assertEquals(3,finalStage.stage());
  t=entry(id);
  String last=attempt("seat-cancellation","seat-v1","MYSQL",10,10,v2,t.plusSeconds(1));
  var complete=service.accept(id,3,finalStage.checkpoint(),last,false);
  assertEquals("COMPLETE",complete.status());assertEquals(4,complete.stage());assertEquals(5,complete.events().size());
  assertEquals(complete.events().get(1).sourceHash(),complete.events().get(2).sourceHash());
  assertEquals(complete.events().get(3).sourceHash(),complete.events().get(4).sourceHash());
  assertNotEquals(id,service.start().id());assertEquals(4,service.get(id).stage());
 }
 @Test void hashingIsOrderIndependentButCodeSensitiveAndAbandonmentPersists(){
  var a=files("x");var b=new LinkedHashMap<String,String>();SpringProjectRunner.FILES.reversed().forEach(n->b.put(n,a.get(n)));
  assertEquals(ProgressiveProjectService.sourceHash(a),ProgressiveProjectService.sourceHash(b));
  assertNotEquals(ProgressiveProjectService.sourceHash(a),ProgressiveProjectService.sourceHash(files("x ")));
  assertThrows(IllegalArgumentException.class,()->ProgressiveProjectService.sourceHash(Map.of("unexpected","x")));
  var s=service.start();assertEquals("ABANDONED",service.abandon(s.id(),0,0).status());
  assertThrows(ResponseStatusException.class,()->service.abandon(s.id(),0,0));assertNotEquals(s.id(),service.start().id());
 }
 private Map<String,String> files(String value){var m=new LinkedHashMap<String,String>();SpringProjectRunner.FILES.forEach(n->m.put(n,value+" "+n));return m;}
 private LocalDateTime entry(String id){var t=LocalDateTime.now().minusMinutes(1);db.update("UPDATE progressive_project_sessions SET entered_at=? WHERE id=?",t,id);return t;}
 private String attempt(String challenge,String revision,String engine,int passed,int total,Map<String,String> files,LocalDateTime time)throws Exception{
  String id=UUID.randomUUID().toString();db.update("INSERT INTO spring_project_attempts(id,challenge_id,revision,engine,source_json,result,passed,total,created_at) VALUES(?,?,?,?,?,?,?,?,?)",id,challenge,revision,engine,mapper.writeValueAsString(files),passed==total?"PASS":"FAIL",passed,total,time);return id;
 }
}
