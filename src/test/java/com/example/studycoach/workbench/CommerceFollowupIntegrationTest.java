package com.example.studycoach.workbench;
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
class CommerceFollowupIntegrationTest {
 @Autowired JdbcTemplate db;
 @Autowired RetentionService retention;
 @Autowired CommerceFollowupController followup;
 @Test void readsOnlyCurrentSelfRatingsAndFirstStandaloneEvidence(){
  var anchor=LocalDateTime.now().minusDays(10);
  String v3=UUID.randomUUID().toString(),v4=UUID.randomUUID().toString(),v5=UUID.randomUUID().toString();
  insert("commerce_evolution_attempts",v3,3,18,null,anchor.minusDays(2));
  insert("commerce_evolution_v4_attempts",v4,4,26,v3,anchor.minusDays(1));
  insert("commerce_evolution_v5_attempts",v5,5,34,v4,anchor);
  var card=retention.cards().stream().filter(c->c.nodeId().equals("s-transaction")&&c.kind().equals("RECALL")).findFirst().orElseThrow();
  rating(card.id(),card.revision(),"SELF","GOOD",anchor.plusHours(12));
  rating(card.id(),card.revision(),"AI_CONSERVATIVE","AGAIN",anchor.plusDays(1));
  rating(card.id(),"old","SELF","GOOD",anchor.plusDays(1).plusHours(1));
  rating(card.id(),card.revision(),"SELF","AGAIN",anchor.plusDays(1).plusHours(2));
  rating(card.id(),card.revision(),"SELF","GOOD",anchor.plusDays(2));
  exam("H2","PROGRESSIVE",10,anchor.minusDays(4));
  exam("H2","STANDALONE",3,anchor.minusDays(1));
  exam("H2","STANDALONE",10,anchor.plusDays(8));
  var result=followup.report(v5).getBody();
  assertNotNull(result);
  assertEquals("AGAIN",result.windows().getFirst().firstSelfRatings().getFirst().rating());
  assertEquals(1,result.windows().getFirst().firstSelfRatings().size());
  assertEquals("MISSED",result.windows().get(1).status());
  assertEquals(3,result.firstStandaloneExams().stream().filter(e->e.engine().equals("H2")).findFirst().orElseThrow().passed());
  assertThrows(ResponseStatusException.class,()->followup.report(v4));
 }
 void insert(String table,String id,int stage,int total,String base,LocalDateTime at){
  db.update("INSERT INTO "+table+"(id,stage,revision,engine,result,passed,total,source_hash,baseline_id,source_json,case_json,created_at) VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
   id,stage,CommerceEvolutionRunner.revision(stage),"MYSQL","PASS",total,total,"a".repeat(64),base,"{}","[]",at);
 }
 void rating(String card,String revision,String origin,String value,LocalDateTime at){
  String id=UUID.randomUUID().toString();
  db.update("INSERT INTO retention_sessions(id,created_at,status) VALUES(?,?,?)",id,at,"DONE");
  db.update("INSERT INTO retention_items(session_id,position,card_id,revision,answer,rating,rating_origin,assessed_at) VALUES(?,?,?,?,?,?,?,?)",id,0,card,revision,"answer",value,origin,at);
 }
 void exam(String engine,String context,int passed,LocalDateTime at){
  db.update("INSERT INTO spring_project_attempts(id,challenge_id,revision,source_json,result,passed,total,engine,training_context,created_at) VALUES(?,?,?,?,?,?,?,?,?,?)",
   UUID.randomUUID().toString(),"seat-cancellation","seat-v1","{}",passed==10?"PASS":"FAIL",passed,10,engine,context,at);
 }
}
