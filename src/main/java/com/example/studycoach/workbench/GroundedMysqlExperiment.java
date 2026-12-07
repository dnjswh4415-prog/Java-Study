package com.example.studycoach.workbench;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import static org.springframework.http.HttpStatus.*;

/** Fixed SQL only, private network namespace, one disposable database per execution. */
@Component
public class GroundedMysqlExperiment {
 static final Set<String> IDS=Set.of("M84-INDEX","M84-EXPLAIN","M84-COUNT","M84-UNIQUE","M84-MVCC","M84-TX","M84-DEADLOCK");
 private final boolean enabled;
 private final Semaphore slot=new Semaphore(1);
 public GroundedMysqlExperiment(@Value("${coach.grounded.mysql-enabled:false}") boolean enabled){this.enabled=enabled;}
 boolean enabled(){return enabled;}
 GroundedExperiment.Result run(String id){
  if(!IDS.contains(id))throw new ResponseStatusException(NOT_FOUND);
  if(!enabled)throw new ResponseStatusException(SERVICE_UNAVAILABLE,"MySQL 근거 실험을 먼저 활성화하세요.");
  if(!slot.tryAcquire())throw new ResponseStatusException(TOO_MANY_REQUESTS,"다른 MySQL 근거 실험이 진행 중입니다.");
  try(var db=SpringProjectMysql.start();var a=new Session(db.evidenceClient())){
   String version=a.one("SELECT VERSION()");
   if(!version.matches("8\\.4\\.[0-9]+(?:[-.][a-zA-Z0-9._-]+)?")||version.toLowerCase(Locale.ROOT).contains("mariadb"))
    return result(id,"UNVERIFIED","","","MySQL 8.4 버전이 확인되지 않았습니다.");
   String prefix="MySQL "+version+" / 격리 InnoDB · ";
   return switch(id){
    case "M84-INDEX","M84-EXPLAIN" -> {
     a.ok("CREATE TABLE sample(id INT PRIMARY KEY, category CHAR(1) NOT NULL, qty INT NOT NULL, INDEX idx_cat_qty(category,qty)) ENGINE=InnoDB");
     a.ok("INSERT INTO sample VALUES (1,'A',5),(2,'A',2),(3,'B',1)");
     String columns=a.one("SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX) FROM information_schema.statistics WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='sample' AND INDEX_NAME='idx_cat_qty'");
     String[] plan=a.one("EXPLAIN SELECT id FROM sample WHERE category='A' AND qty>=1").split("\t",-1);
     if(plan.length!=12)throw unavailable();
     boolean candidate=Arrays.asList(plan[5].split(",")).contains("idx_cat_qty");
     boolean estimate=plan[9].matches("[0-9]+");
     yield compare(id,"columns=category,qty; candidate=true; rowsEstimate=true","columns="+columns+"; candidate="+candidate+"; rowsEstimate="+estimate,prefix+"선택 인덱스="+plan[6]+", rows 추정="+plan[9]+". 해당 데이터의 일반 EXPLAIN이며 실행 시간이나 항상 인덱스를 선택한다는 뜻이 아닙니다.");
    }
    case "M84-COUNT" -> {
     a.ok("CREATE TABLE parent_items(id INT PRIMARY KEY) ENGINE=InnoDB; CREATE TABLE child_items(id INT PRIMARY KEY,parent_id INT) ENGINE=InnoDB; INSERT INTO parent_items VALUES(1),(2); INSERT INTO child_items VALUES(10,1),(11,1)");
     String rows=String.join(" | ",a.query("SELECT p.id,COUNT(*),COUNT(c.id) FROM parent_items p LEFT JOIN child_items c ON c.parent_id=p.id GROUP BY p.id ORDER BY p.id")).replace('\t',',');
     yield compare(id,"1,2,2 | 2,1,0",rows,prefix+"각 행은 부모 ID, COUNT(*), COUNT(자식 ID)입니다. 외부 조인의 NULL 확장 행을 확인합니다.");
    }
    case "M84-UNIQUE" -> {
     a.ok("CREATE TABLE sample(id INT PRIMARY KEY, request_key VARCHAR(20) UNIQUE) ENGINE=InnoDB; INSERT INTO sample VALUES(1,NULL),(2,NULL),(3,'key')");
     var duplicate=a.query("INSERT INTO sample VALUES(4,'key')");
     if(!isError(duplicate,1062))throw unavailable();
     String counts=a.one("SELECT COUNT(*),COUNT(request_key) FROM sample").replace('\t',',');
     yield compare(id,"rows/nonNull=3,1; duplicateError=1062","rows/nonNull="+counts+"; duplicateError=1062",prefix+"nullable UNIQUE의 NULL 두 건과 동일한 비NULL 키 거부를 비교합니다. NOT NULL 설정은 별도입니다.");
    }
    case "M84-MVCC" -> {
     seed(a);
     try(var b=new Session(db.evidenceClient())){
      a.ok("SET SESSION TRANSACTION ISOLATION LEVEL REPEATABLE READ; START TRANSACTION");
      String rr1=a.one("SELECT qty FROM sample WHERE id=1");
      b.ok("UPDATE sample SET qty=4 WHERE id=1");
      String rr2=a.one("SELECT qty FROM sample WHERE id=1");a.ok("COMMIT");
      a.ok("SET SESSION TRANSACTION ISOLATION LEVEL READ COMMITTED; START TRANSACTION");
      String rc1=a.one("SELECT qty FROM sample WHERE id=1");
      b.ok("UPDATE sample SET qty=2 WHERE id=1");
      String rc2=a.one("SELECT qty FROM sample WHERE id=1");a.ok("ROLLBACK");
      yield compare(id,"RR=5,5; RC=4,2","RR="+rr1+","+rr2+"; RC="+rc1+","+rc2,prefix+"서로 다른 실제 연결의 일반 SELECT와 커밋된 UPDATE만 비교합니다. 잠금 읽기는 별도입니다.");
     }
    }
    case "M84-TX" -> {
     seed(a);
     try(var b=new Session(db.evidenceClient())){
      b.ok("SET SESSION innodb_lock_wait_timeout=1; SET SESSION TRANSACTION ISOLATION LEVEL READ COMMITTED; START TRANSACTION; UPDATE sample SET qty=7 WHERE id=2");
      a.ok("START TRANSACTION; UPDATE sample SET qty=4 WHERE id=1");
      var timeout=b.query("UPDATE sample SET qty=3 WHERE id=1");
      if(!isError(timeout,1205))throw unavailable();
      String own=b.one("SELECT qty FROM sample WHERE id=2");
      b.ok("COMMIT");a.ok("ROLLBACK");
      String final1=a.one("SELECT qty FROM sample WHERE id=1"),final2=a.one("SELECT qty FROM sample WHERE id=2");
      yield compare(id,"timeout=1205; priorWrite=7; final=5,7","timeout=1205; priorWrite="+own+"; final="+final1+","+final2,prefix+"잠금 대기 실패 후 이전 문장 유지와 명시적 커밋/롤백을 관찰합니다. 데드락 피해자 선택은 검증하지 않습니다.");
     }
    }
    case "M84-DEADLOCK" -> {
     seed(a);
     try(var b=new Session(db.evidenceClient());var pool=Executors.newVirtualThreadPerTaskExecutor()){
      a.ok("SET SESSION innodb_lock_wait_timeout=3; START TRANSACTION; UPDATE sample SET qty=4 WHERE id=1");
      b.ok("SET SESSION innodb_lock_wait_timeout=3; START TRANSACTION; UPDATE sample SET qty=4 WHERE id=2");
      var fa=pool.submit(()->a.query("UPDATE sample SET qty=3 WHERE id=2"));
      var fb=pool.submit(()->b.query("UPDATE sample SET qty=3 WHERE id=1"));
      List<String> ar,br;
      try{ar=fa.get(12,TimeUnit.SECONDS);br=fb.get(12,TimeUnit.SECONDS);}
      catch(InterruptedException e){Thread.currentThread().interrupt();throw unavailable();}
      catch(ExecutionException|TimeoutException e){throw unavailable();}
      boolean av=isError(ar,1213),bv=isError(br,1213);
      if(av==bv||!(av?br:ar).isEmpty())throw unavailable();
      Session winner=av?b:a,victim=av?a:b;
      winner.ok("ROLLBACK");
      String prior=victim.one("SELECT qty FROM sample WHERE id="+(av?1:2));
      victim.ok("ROLLBACK");
      String final1=a.one("SELECT qty FROM sample WHERE id=1"),final2=a.one("SELECT qty FROM sample WHERE id=2");
      yield compare(id,"victims=1; victimPrior=5; final=5,5","victims=1; victimPrior="+prior+"; final="+final1+","+final2,prefix+"두 실제 세션이 반대 순서로 행을 갱신했습니다. 오류 1213 피해자의 이전 갱신도 롤백됐는지 확인합니다. 피해자 세션 "+(av?"A":"B")+"는 고정되지 않습니다.");
     }
    }
    default -> throw new IllegalArgumentException("unsupported experiment");
   };
  }catch(IOException e){throw unavailable();}
  finally{slot.release();}
 }
 private static void seed(Session s){s.ok("CREATE TABLE sample(id INT PRIMARY KEY,qty INT NOT NULL) ENGINE=InnoDB; INSERT INTO sample VALUES(1,5),(2,5)");}
 private static boolean isError(List<String> rows,int code){return rows.size()==1&&rows.getFirst().matches("ERROR "+code+" .*");}
 private static GroundedExperiment.Result compare(String id,String expected,String actual,String limits){return result(id,expected.equals(actual)?"PASS":"FAIL",expected,actual,limits);}
 private static GroundedExperiment.Result result(String id,String status,String expected,String actual,String limits){return new GroundedExperiment.Result(id,Runtime.version().feature(),status,expected,actual,limits);}
 private static ResponseStatusException unavailable(){return new ResponseStatusException(SERVICE_UNAVAILABLE,"격리 MySQL 실험을 완료하지 못했습니다. Docker 및 실행 환경을 확인하세요.");}
 /** Each query ends with a unique marker. No user input reaches the client. */
 private static final class Session implements AutoCloseable {
  private final Process process;
  private final BufferedWriter input;
  private final BlockingQueue<String> lines=new ArrayBlockingQueue<>(128);
  private final Thread reader;
  private volatile boolean broken;
  Session(List<String> command)throws IOException{
   process=new ProcessBuilder(command).redirectErrorStream(true).start();
   input=new BufferedWriter(new OutputStreamWriter(process.getOutputStream(),StandardCharsets.UTF_8));
   reader=Thread.startVirtualThread(()->{
    try(var r=new BufferedReader(new InputStreamReader(process.getInputStream(),StandardCharsets.UTF_8))){
     String line;
     while((line=r.readLine())!=null){
      if(line.length()>2048||!lines.offer(line)){broken=true;break;}
     }
    }catch(IOException ignored){broken=true;}
    finally{broken=true;}
   });
  }
  List<String> query(String sql){
   String marker="done_"+UUID.randomUUID().toString().replace("-","");
   try{
    if(broken)throw unavailable();
    input.write(sql+";\nSELECT '"+marker+"';\n");input.flush();
    var result=new ArrayList<String>();long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(8);
    while(System.nanoTime()<until){
     String line=lines.poll(100,TimeUnit.MILLISECONDS);
     if(marker.equals(line))return List.copyOf(result);
     if(line!=null){if(result.size()>=30)throw unavailable();result.add(line);}
     else if(broken)throw unavailable();
    }
    throw unavailable();
   }catch(IOException e){throw unavailable();}
   catch(InterruptedException e){Thread.currentThread().interrupt();throw unavailable();}
  }
  void ok(String sql){if(!query(sql).isEmpty())throw unavailable();}
  String one(String sql){var r=query(sql);if(r.size()!=1||r.getFirst().startsWith("ERROR "))throw unavailable();return r.getFirst();}
  @Override public void close(){
   process.destroyForcibly();
   try{input.close();}catch(IOException ignored){}
   reader.interrupt();
  }
 }
}
