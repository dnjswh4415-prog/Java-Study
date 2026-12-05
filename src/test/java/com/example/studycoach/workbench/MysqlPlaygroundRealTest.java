package com.example.studycoach.workbench;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;
@EnabledIfEnvironmentVariable(named="MYSQL_PLAYGROUND_SMOKE",matches="true")
class MysqlPlaygroundRealTest {
 @Test void arbitrarySchemaDmlAndTransactionAndFreshSecondRun(){
  var p=new MysqlPlayground(true);
  var r=p.run("CREATE TABLE custom_items(id INT PRIMARY KEY,n INT); INSERT INTO custom_items VALUES(7,5); START TRANSACTION; UPDATE custom_items SET n=3; ROLLBACK; SELECT n FROM custom_items;");
  assertTrue(r.success(),r.output());assertTrue(r.output().contains("n\n5"));
  var second=p.run("SELECT * FROM custom_items;");
  assertFalse(second.success());assertTrue(second.output().contains("doesn't exist"),second.output());
 }
 @Test void privilegedSchemaIsDenied(){
  var r=new MysqlPlayground(true).run("SELECT * FROM mysql.user;");
  assertFalse(r.success());
 }
}
