package com.example.studycoach.workbench;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
class MysqlCourseEngineTest {
 @Test void readOnlyInputContract(){
  assertEquals("SELECT id FROM products",MysqlCourseEngine.validate(" SELECT id FROM products; "));
  assertEquals("WITH t AS (SELECT 1) SELECT * FROM t",MysqlCourseEngine.validate("WITH t AS (SELECT 1) SELECT * FROM t"));
  for(String sql:new String[]{"DELETE FROM products","SELECT 1; SELECT 2","SELECT 1 INTO OUTFILE '/tmp/x'","SELECT SLEEP(10)","SELECT * FROM products FOR UPDATE","SELECT /*!50000 1 */","SELECT @a:=1","SELECT #x","WITH t AS (SELECT 1) DELETE FROM products","SELECT LOAD_FILE('/tmp/x')","SELECT 1; -- hi"})
   assertThrows(ResponseStatusException.class,()->MysqlCourseEngine.validate(sql),sql);
  assertThrows(ResponseStatusException.class,()->MysqlCourseEngine.validate("SELECT '"+ "가".repeat(1700)+"'"));
 }
 @Test void disabledDoesNotConnect(){assertEquals(503,assertThrows(ResponseStatusException.class,()->new MysqlCourseEngine(false).run("SELECT 1",false)).getStatusCode().value());}
}
