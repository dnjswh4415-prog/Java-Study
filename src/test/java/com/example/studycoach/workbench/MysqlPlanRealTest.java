package com.example.studycoach.workbench;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;
@EnabledIfEnvironmentVariable(named="MYSQL_SMOKE",matches="true")
class MysqlPlanRealTest {
 @Test void planIsActualMysqlAndNotExecution(){
  var p=new MysqlCourseEngine(true).explain("SELECT id FROM products WHERE id=1");
  assertEquals("course_a",p.dataset());assertTrue(p.version().startsWith("8.4."));
  assertFalse(p.rows().isEmpty());assertEquals("PRIMARY",p.rows().getFirst().get("key"));
 }
}
