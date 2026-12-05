package com.example.springcourse;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest @ActiveProfiles("mysql")
@EnabledIfEnvironmentVariable(named="MYSQL_SMOKE",matches="true")
class MysqlJpaLabTest {
 @Autowired ItemService service;
 @Autowired ItemRepository repository;
 @Autowired JdbcTemplate jdbc;
 @MockitoSpyBean ReservationAudit audit;
 @Test void actualMysqlDirtyCheckingAndRollback(){
  assertTrue(jdbc.queryForObject("SELECT VERSION()",String.class).startsWith("8.4."));
  assertEquals("course_jpa",jdbc.queryForObject("SELECT DATABASE()",String.class));
  long id=service.create("mysql-jpa",5).id();
  assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
  service.reserve(id,2);
  assertEquals(3,jdbc.queryForObject("SELECT quantity FROM course_items WHERE id=?",Integer.class,id));
  assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM course_reservations WHERE item_id=?",Integer.class,id));
  doAnswer(invocation->{
   repository.flush();
   assertEquals(2,jdbc.queryForObject("SELECT quantity FROM course_items WHERE id=?",Integer.class,id));
   throw new IllegalStateException("audit failure");
  }).when(audit).record(id,1);
  assertThrows(IllegalStateException.class,()->service.reserve(id,1));
  assertEquals(3,repository.findById(id).orElseThrow().getQuantity());
  assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM course_reservations WHERE item_id=?",Integer.class,id));
  assertEquals(3,jdbc.queryForObject("SELECT quantity FROM course_items WHERE id=?",Integer.class,id));
 }
}
