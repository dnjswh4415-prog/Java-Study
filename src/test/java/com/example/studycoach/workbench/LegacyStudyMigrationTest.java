package com.example.studycoach.workbench;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import java.nio.file.*;
import java.util.zip.ZipFile;
import static org.junit.jupiter.api.Assertions.*;

/** File-backed legacy fixture, never the user's live database. */
class LegacyStudyMigrationTest {
 @TempDir Path temp;
 @Test void backupRestoreAndRepeatedAdditiveMigrationPreserveLegacyAnswersAndMarks()throws Exception{
  var original=new DriverManagerDataSource("jdbc:h2:file:"+temp.resolve("study-coach-db"),"sa","");
  var old=new JdbcTemplate(original);
  old.execute("""
   CREATE TABLE blank_exam_attempts (
    id VARCHAR(36) PRIMARY KEY, task_id VARCHAR(40) NOT NULL, revision VARCHAR(40) NOT NULL,
    source_code CLOB NOT NULL, passed INT NOT NULL, total INT NOT NULL, feedback VARCHAR(300) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
   )
   """);
  new ResourceDatabasePopulator(new ClassPathResource("schema-daily-learning.sql")).execute(original);
  old.update("INSERT INTO blank_exam_attempts(id,task_id,revision,source_code,passed,total,feedback) VALUES('legacy','stock','blank-v1','legacy code',3,5,'legacy feedback')");
  old.update("INSERT INTO daily_learning_plans(plan_day,minutes,target_id,snapshot) VALUES(DATE '2026-12-01',60,'stock','legacy snapshot')");
  old.update("INSERT INTO daily_learning_marks(plan_day,step_id) VALUES(DATE '2026-12-01','concept')");
  var backup=new StudyBackupService(original,temp.resolve("backups")).create();
  Path dest=Files.createDirectory(temp.resolve("restored"));
  try(var z=new ZipFile(Path.of(backup.directory(),"study-backup.zip").toFile());var in=z.getInputStream(z.getEntry("study-coach-db.mv.db"))){Files.copy(in,dest.resolve("study-coach-db.mv.db"));}
  var restored=new DriverManagerDataSource("jdbc:h2:file:"+dest.resolve("study-coach-db"),"sa","");
  var migrations=new ResourceDatabasePopulator(new ClassPathResource("schema-blank-exam.sql"),new ClassPathResource("schema-daily-learning.sql"),new ClassPathResource("schema-curriculum-history.sql"),new ClassPathResource("schema-study-activity.sql"));
  migrations.execute(restored);
  var db=new JdbcTemplate(restored);
  assertEquals("UNKNOWN",db.queryForObject("SELECT assistance FROM blank_exam_attempts WHERE id='legacy'",String.class));
  assertNull(db.queryForObject("SELECT reported_minutes FROM blank_exam_attempts WHERE id='legacy'",Integer.class));
  db.update("UPDATE blank_exam_attempts SET assistance='NO_AI_REPORTED',reported_minutes=15 WHERE id='legacy'");
  db.update("INSERT INTO study_activity_daily VALUES(DATE '2026-12-01','deep-numbers','PRACTICE',15000)");
  migrations.execute(restored);
  assertEquals("legacy code",db.queryForObject("SELECT source_code FROM blank_exam_attempts WHERE id='legacy'",String.class));
  assertEquals(3,db.queryForObject("SELECT passed FROM blank_exam_attempts WHERE id='legacy'",Integer.class));
  assertEquals("NO_AI_REPORTED",db.queryForObject("SELECT assistance FROM blank_exam_attempts WHERE id='legacy'",String.class));
  assertEquals(15,db.queryForObject("SELECT reported_minutes FROM blank_exam_attempts WHERE id='legacy'",Integer.class));
  assertEquals("legacy snapshot",db.queryForObject("SELECT snapshot FROM daily_learning_plans",String.class));
  assertEquals("concept",db.queryForObject("SELECT step_id FROM daily_learning_marks",String.class));
  assertEquals(15000L,db.queryForObject("SELECT observed_ms FROM study_activity_daily",Long.class));
  assertEquals(1,old.queryForObject("SELECT COUNT(*) FROM blank_exam_attempts",Integer.class));
  assertThrows(org.springframework.dao.DataAccessException.class,()->old.queryForObject("SELECT assistance FROM blank_exam_attempts",String.class));
 }
}
