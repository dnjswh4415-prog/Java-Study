package com.example.studycoach.workbench;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;
@EnabledIfEnvironmentVariable(named="MYSQL_SMOKE",matches="true")
class MysqlMutationRealTest {
 private final MysqlMutationEngine e=new MysqlMutationEngine(new MysqlCourseEngine(true));
 @Test void realDdlConstraints(){
  String correct="CREATE TABLE reservations (id INT PRIMARY KEY, product_id INT NOT NULL, quantity INT NOT NULL CHECK (quantity > 0), FOREIGN KEY (product_id) REFERENCES stock(id)) ENGINE=InnoDB";
  assertTrue(e.run("design",correct,false).passed());
  assertFalse(e.run("design",correct.replace(" CHECK (quantity > 0)",""),true).passed());
  assertTrue(e.run("design",correct,true).passed());
 }
 @Test void dmlIsRelativeAndReset(){
  String sql="UPDATE stock SET quantity=quantity-2 WHERE id=1; INSERT INTO reservations (id,product_id,quantity) VALUES (10,1,2); DELETE FROM reservations WHERE id=99";
  assertTrue(e.run("dml",sql,false).passed());assertTrue(e.run("dml",sql,true).passed());
  assertFalse(e.run("dml",sql.replace("quantity-2","3"),true).passed());
  assertTrue(e.run("dml",sql,false).passed());
 }
 @Test void actualRollbackAndCommit(){
  String sql="START TRANSACTION; UPDATE stock SET quantity=quantity-2 WHERE id=1; ROLLBACK; START TRANSACTION; UPDATE stock SET quantity=quantity-1 WHERE id=1; COMMIT";
  assertTrue(e.run("transaction",sql,false).passed());assertTrue(e.run("transaction",sql,true).passed());
  assertFalse(e.run("transaction",sql.replace("quantity-2","quantity-1"),false).passed());
 }
}
