package com.example.studycoach.workbench;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import javax.sql.DataSource;
import java.nio.file.*;
import java.io.*;
import java.security.*;
import java.util.HexFormat;
import java.util.concurrent.Semaphore;
import static org.springframework.http.HttpStatus.*;
@Service
public class StudyBackupService{
 private final DataSource source;private final Path root;private final Semaphore slot=new Semaphore(1);
 @Autowired public StudyBackupService(DataSource source){this(source,Path.of("study-backups"));}
 StudyBackupService(DataSource source,Path root){this.source=source;this.root=root.toAbsolutePath().normalize();}
 public Backup create(){
  if(!slot.tryAcquire())throw new ResponseStatusException(TOO_MANY_REQUESTS);
  Path folder=null;
  try(var connection=source.getConnection()){
   if(!connection.getMetaData().getURL().startsWith("jdbc:h2:file:"))throw new ResponseStatusException(CONFLICT,"파일 기반 로컬 H2만 백업할 수 있습니다.");
   Files.createDirectories(root);folder=Files.createTempDirectory(root,"snapshot-");Path zip=folder.resolve("study-backup.zip");
   try(var statement=connection.createStatement()){statement.execute("BACKUP TO '"+zip.toString().replace("'","''")+"'");}
   if(!Files.isRegularFile(zip)||Files.size(zip)==0)throw new IOException("missing backup");
   var digest=MessageDigest.getInstance("SHA-256");try(var in=Files.newInputStream(zip)){byte[] b=new byte[8192];for(int n;(n=in.read(b))!=-1;)digest.update(b,0,n);}
   String hash=HexFormat.of().formatHex(digest.digest());Files.writeString(folder.resolve("study-backup.sha256"),hash+"\n",StandardOpenOption.CREATE_NEW);
   return new Backup(folder.toString(),Files.size(zip),hash,"H2 일관 백업. 개인정보와 학습 답안이 포함될 수 있으므로 로컬 보관하세요. 복구는 별도 새 폴더로만 진행합니다.");
  }catch(ResponseStatusException e){throw e;}catch(Exception e){throw new ResponseStatusException(INTERNAL_SERVER_ERROR,"백업 실패. 미완성 폴더가 있으면 직접 확인하세요.");}finally{slot.release();}
 }
 public record Backup(String directory,long bytes,String sha256,String notice){}
}
