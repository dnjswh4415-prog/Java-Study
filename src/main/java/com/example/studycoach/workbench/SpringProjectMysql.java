package com.example.studycoach.workbench;
import org.springframework.web.server.ResponseStatusException;
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;
/** Private network namespace shared only by the disposable judge and DB. */
final class SpringProjectMysql implements AutoCloseable{
 private final String name="spring-project-db-"+UUID.randomUUID();
 private final String password=UUID.randomUUID().toString();
 static SpringProjectMysql start(){
  var db=new SpringProjectMysql();
  try{
   int rc=command(List.of("docker","run","-d","--rm","--pull=never","--name",db.name,"--network=none","--security-opt=no-new-privileges","--memory=1g","--memory-swap=1g","--cpus=1","--pids-limit=128","--tmpfs=/var/lib/mysql:rw,nosuid,nodev,size=384m","--tmpfs=/tmp:rw,nosuid,nodev,size=32m","--env=MYSQL_ROOT_PASSWORD="+UUID.randomUUID(),"--env=MYSQL_DATABASE=springlab","--env=MYSQL_USER=learner","--env=MYSQL_PASSWORD="+db.password,"mysql:8.4.6","--local-infile=OFF","--secure-file-priv=NULL","--innodb-buffer-pool-size=96M","--max-connections=24","--collation-server=utf8mb4_0900_as_cs"),20);
   if(rc!=0)throw unavailable();
   var end=System.nanoTime()+TimeUnit.SECONDS.toNanos(60);
   while(System.nanoTime()<end){
    if(command(List.of("docker","exec","--env=MYSQL_PWD="+db.password,db.name,"mysql","--no-defaults","--protocol=TCP","-h","127.0.0.1","-u","learner","--database=springlab","--connect-timeout=2","-e","SELECT 1"),4)==0)return db;
    Thread.sleep(500);
   }
   throw unavailable();
  }catch(InterruptedException e){Thread.currentThread().interrupt();db.close();throw unavailable();}
  catch(RuntimeException e){db.close();throw e;}
 }
 // Only internal fixed experiments use this client; no host port or learner-supplied command.
 // Merge inside the container. Docker can deliver a stdout completion marker before earlier stderr.
 List<String> evidenceClient(){
  return List.of("docker","exec","-i","--env=MYSQL_PWD="+password,name,
    "sh","-c","exec mysql \"$@\" 2>&1","mysql",
    "--no-defaults","--protocol=TCP","-h","127.0.0.1","-u","learner","--database=springlab","--batch","--raw","--skip-column-names","--unbuffered","--force","--skip-reconnect","--connect-timeout=2","--local-infile=0");}
 List<String> arguments(){return List.of("--network=container:"+name,"--env=SPRING_DATASOURCE_URL=jdbc:mysql://127.0.0.1:3306/springlab?sslMode=DISABLED&allowPublicKeyRetrieval=true","--env=SPRING_DATASOURCE_USERNAME=learner","--env=SPRING_DATASOURCE_PASSWORD="+password,"--env=SPRING_DATASOURCE_DRIVER_CLASS_NAME=com.mysql.cj.jdbc.Driver");}
 @Override public void close(){boolean interrupted=Thread.interrupted();try{command(List.of("docker","rm","-f",name),8);}catch(RuntimeException ignored){}finally{if(interrupted)Thread.currentThread().interrupt();}}
 private static int command(List<String> args,int seconds){
  Process p=null;try{p=new ProcessBuilder(args).redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start();p.getOutputStream().close();if(!p.waitFor(seconds,TimeUnit.SECONDS)){p.destroyForcibly();return -1;}return p.exitValue();}
  catch(IOException e){throw unavailable();}catch(InterruptedException e){Thread.currentThread().interrupt();throw unavailable();}finally{if(p!=null&&p.isAlive())p.destroyForcibly();}
 }
 private static ResponseStatusException unavailable(){return new ResponseStatusException(SERVICE_UNAVAILABLE,"격리 MySQL 8.4.6 준비 실패. Docker 이미지 및 리소스를 확인하세요.");}
}
