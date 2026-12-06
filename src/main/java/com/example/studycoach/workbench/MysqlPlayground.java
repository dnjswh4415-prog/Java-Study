package com.example.studycoach.workbench;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import static org.springframework.http.HttpStatus.*;

/** Fresh, network-isolated Docker server for each free SQL run. Never uses the host database. */
@Component
public class MysqlPlayground {
 private final boolean enabled;
 private final Semaphore slot=new Semaphore(1);
 private static final int LIMIT=8192;
 public MysqlPlayground(@Value("${coach.mysql-playground.enabled:false}") boolean enabled){this.enabled=enabled;}
 public boolean enabled(){return enabled;}
 public Result run(String sql){
  if(sql==null||sql.isBlank()||sql.getBytes(StandardCharsets.UTF_8).length>16000)throw new ResponseStatusException(BAD_REQUEST,"SQL은 UTF-8 16000바이트 이하입니다.");
  if(!enabled)throw new ResponseStatusException(SERVICE_UNAVAILABLE,"자유 SQL 실습을 명시적으로 활성화하세요.");
  if(!slot.tryAcquire())throw new ResponseStatusException(TOO_MANY_REQUESTS);
  String name="study-mysql-"+UUID.randomUUID();
  String root=UUID.randomUUID().toString(), password=UUID.randomUUID().toString();
  try{
   var start=exec(List.of("docker","run","-d","--rm","--pull=never","--name",name,
     "--network=none","--security-opt=no-new-privileges","--memory=1g","--memory-swap=1g","--cpus=1","--pids-limit=128",
     "--tmpfs=/var/lib/mysql:rw,nosuid,nodev,size=384m","--tmpfs=/tmp:rw,nosuid,nodev,size=32m",
     "--env=MYSQL_ROOT_PASSWORD="+root,"--env=MYSQL_DATABASE=playground",
     "--env=MYSQL_USER=learner","--env=MYSQL_PASSWORD="+password,
     "mysql:8.4.6","--local-infile=OFF","--secure-file-priv=NULL","--max-execution-time=3000",
     "--max-allowed-packet=1048576","--innodb-lock-wait-timeout=3","--innodb-buffer-pool-size=96M","--max-connections=12"),"",20);
   if(start.exit()!=0)throw unavailable();
   var client=List.of("docker","exec","-i","--env=MYSQL_PWD="+password,name,"mysql","--no-defaults","--protocol=TCP",
       "-h","127.0.0.1","-u","learner","--database=playground","--binary-mode","--batch","--local-infile=0","--skip-reconnect","--connect-timeout=2");
   long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(60);
   boolean ready=false;
   while(System.nanoTime()<end){
    if(exec(client,"SELECT 1;\n",4).exit()==0){ready=true;break;}
    Thread.sleep(500);
   }
   if(!ready)throw unavailable();
   // Environment is per-container. No host mounts, published ports, root login or Docker socket.
   var result=exec(client,sql+"\n",12);
   if(result.exit()==-1)return new Result(false,true,result.truncated(),"실행 시간 제한을 초과했습니다. 컨테이너는 폐기됩니다.");
   return new Result(result.exit()==0,false,result.truncated(),result.output());
  }catch(InterruptedException e){Thread.currentThread().interrupt();throw unavailable();}
  finally{
   boolean interrupted=Thread.interrupted();
   try{exec(List.of("docker","rm","-f",name),"",8);}
   catch(RuntimeException ignored){}
   finally{if(interrupted)Thread.currentThread().interrupt();slot.release();}
  }
 }
 private static ResponseStatusException unavailable(){return new ResponseStatusException(SERVICE_UNAVAILABLE,"Docker와 로컬 mysql:8.4.6 이미지를 확인하세요.");}
 private record Command(int exit,String output,boolean truncated){}
 private Command exec(List<String> args,String input,int seconds){
  Process process=null;
  try{
   process=new ProcessBuilder(args).redirectErrorStream(true).start();
   final Process running=process;
   var bytes=new ByteArrayOutputStream();
   var overflow=new java.util.concurrent.atomic.AtomicBoolean();
   Thread reader=Thread.startVirtualThread(()->{
    try(var stream=running.getInputStream()){
     byte[] b=new byte[1024];int n;
     while((n=stream.read(b))!=-1){
      int available=LIMIT-bytes.size();if(available>0)bytes.write(b,0,Math.min(available,n));
      if(n>available)overflow.set(true);
     }
    }catch(IOException ignored){}
   });
   Thread writer=Thread.startVirtualThread(()->{try(var out=running.getOutputStream()){out.write(input.getBytes(StandardCharsets.UTF_8));}catch(IOException ignored){}});
   boolean done=process.waitFor(seconds,TimeUnit.SECONDS);
   if(!done){process.destroyForcibly();process.waitFor(2,TimeUnit.SECONDS);}
   reader.join(2000);writer.join(1000);
   if(reader.isAlive())return new Command(-1,"출력 수집 제한",true);
   return new Command(done?process.exitValue():-1,bytes.toString(StandardCharsets.UTF_8),overflow.get());
  }catch(IOException e){throw unavailable();}
  catch(InterruptedException e){Thread.currentThread().interrupt();throw unavailable();}
  finally{if(process!=null&&process.isAlive())process.destroyForcibly();}
 }
 public record Result(boolean success,boolean timedOut,boolean truncated,String output){}
}
