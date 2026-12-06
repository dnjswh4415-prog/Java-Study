package com.example.studycoach.workbench;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import java.nio.file.*;
import java.util.zip.ZipFile;
import static org.junit.jupiter.api.Assertions.*;
class StudyBackupTest{
 @TempDir Path temp;
 @Test void realFileBackupContainsDatabaseAndRejectsMemory()throws Exception{
  var data=new DriverManagerDataSource("jdbc:h2:file:"+temp.resolve("study-coach-db"),"sa","");
  var db=new JdbcTemplate(data);db.execute("CREATE TABLE sample(id INT PRIMARY KEY)");db.update("INSERT INTO sample VALUES(42)");
  var b=new StudyBackupService(data,temp.resolve("backups")).create();var folder=Path.of(b.directory());
  assertEquals(b.sha256(),Files.readString(folder.resolve("study-backup.sha256")).strip());
  try(var z=new ZipFile(folder.resolve("study-backup.zip").toFile())){var entry=z.getEntry("study-coach-db.mv.db");assertNotNull(entry);var dest=Files.createDirectory(temp.resolve("restored"));try(var in=z.getInputStream(entry)){Files.copy(in,dest.resolve("study-coach-db.mv.db"));}var restored=new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:file:"+dest.resolve("study-coach-db"),"sa",""));assertEquals(42,restored.queryForObject("SELECT id FROM sample",Integer.class));}
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->new StudyBackupService(new DriverManagerDataSource("jdbc:h2:mem:backup-test","sa",""),temp).create());
 }
}
