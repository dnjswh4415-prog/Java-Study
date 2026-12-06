package com.example.studycoach.workbench;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest @ActiveProfiles("test") @Transactional
class DiscoveredRelationsTest{
 @Autowired JdbcTemplate jdbc;
 @Autowired DiscoveredRelationsController service;
 @Test void repeatedDifferentDaysNotSameDayAndDoesNotInferDirection(){
  for(int i=0;i<3;i++){
   String id="relation-test-"+i;
   jdbc.update("INSERT INTO retention_sessions(id,created_at,status) VALUES(?,?,'DONE')",id,java.sql.Timestamp.valueOf("2026-12-0"+(i==2?4:3)+" 12:00:00"));
   jdbc.update("INSERT INTO retention_items(session_id,position,card_id,revision,answer,rating,assessed_at) VALUES(?,0,'s-ioc-recall','retention-v1','a','AGAIN',CURRENT_TIMESTAMP)",id);
   jdbc.update("INSERT INTO retention_items(session_id,position,card_id,revision,answer,rating,assessed_at) VALUES(?,1,'m-index-recall','retention-v1','a','HARD',CURRENT_TIMESTAMP)",id);
   if(i==1)assertTrue(service.candidates().stream().noneMatch(c->c.a().equals("m-index")&&c.b().equals("s-ioc")));
  }
  assertTrue(service.candidates().stream().anyMatch(c->c.a().equals("m-index")&&c.b().equals("s-ioc")&&c.distinctDays()==2));
 }
}
