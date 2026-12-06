package com.example.studycoach.workbench;
import java.nio.file.Path;
import java.sql.DriverManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import static org.junit.jupiter.api.Assertions.*;
class WorkbenchPersistenceTest {
 @TempDir Path temp;
 @Test void additiveMigrationIsRepeatableAndRecordsSurviveReopen()throws Exception{
  String url="jdbc:h2:file:"+temp.resolve("history").toAbsolutePath();
  try(var c=DriverManager.getConnection(url,"sa","")){
   c.createStatement().execute("CREATE TABLE old_learning(id INT PRIMARY KEY, note VARCHAR(100))");
   c.createStatement().execute("INSERT INTO old_learning VALUES(1,'keep old record')");
   ScriptUtils.executeSqlScript(c,new ClassPathResource("schema-workbench.sql"));
   c.createStatement().execute("INSERT INTO workbench_drafts(task_id,source_code,revision) VALUES(1101,'draft survives',1)");
   c.createStatement().execute("INSERT INTO workbench_submissions(task_id,task_snapshot,source_code,passed_tests,total_tests,feedback) VALUES(1101,'{\"title\":\"original\"}','submitted code',1,4,'mismatch')");
   c.createStatement().execute("INSERT INTO workbench_reviews(task_id,due_date) VALUES(1101,DATE '2026-12-07')");
  }
  try(var c=DriverManager.getConnection(url,"sa","")){
   ScriptUtils.executeSqlScript(c,new ClassPathResource("schema-workbench.sql"));
   for(String table:new String[]{"old_learning","workbench_drafts","workbench_submissions","workbench_reviews"})try(var rs=c.createStatement().executeQuery("SELECT COUNT(*) FROM "+table)){assertTrue(rs.next());assertEquals(1,rs.getInt(1));}
   try(var rs=c.createStatement().executeQuery("SELECT source_code,task_snapshot FROM workbench_submissions")){assertTrue(rs.next());assertEquals("submitted code",rs.getString(1));assertEquals("{\"title\":\"original\"}",rs.getString(2));}
  }
 }
}
