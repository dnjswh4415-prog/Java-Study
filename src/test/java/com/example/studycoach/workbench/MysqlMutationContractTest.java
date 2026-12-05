package com.example.studycoach.workbench;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
class MysqlMutationContractTest {
 @Test void rejectsCrossSchemaAndUnboundedSql(){
  for(String sql:new String[]{"DROP TABLE stock","UPDATE course_a.products SET stock=0","UPDATE stock SET quantity=0 WHERE id=1; SELECT 1","UPDATE stock SET quantity=0 WHERE id=2","CREATE TABLE reservations AS SELECT 1","UPDATE stock SET quantity=0 WHERE id=1 -- hi"})
   assertThrows(ResponseStatusException.class,()->MysqlMutationEngine.validate("dml",sql));
  assertThrows(ResponseStatusException.class,()->MysqlMutationEngine.validate("design","CREATE TABLE reservations (id INT PRIMARY KEY, product_id INT NOT NULL, quantity INT NOT NULL, FOREIGN KEY (product_id) REFERENCES other.stock(id))"));
 }
}
