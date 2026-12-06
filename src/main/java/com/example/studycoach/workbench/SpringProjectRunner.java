package com.example.studycoach.workbench;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import static org.springframework.http.HttpStatus.*;
/** Fixed project and test image; learner code is never compiled or executed in the app JVM. */
@Component
public class SpringProjectRunner {
 public static final List<String> FILES=List.of("ReservationController.java","ReservationService.java","ProductRepository.java");
 public static final String IMAGE="java-study-spring-judge:1.0.0";
 private static final int OUTPUT_LIMIT=4096;
 private final boolean enabled;
 private final Semaphore slot=new Semaphore(1);
 public SpringProjectRunner(@Value("${coach.spring-project.enabled:false}") boolean enabled){this.enabled=enabled;}
 public boolean enabled(){return enabled;}
 public Run run(Mode mode,Map<String,String> files){
  validate(files);
  if(!enabled)throw new ResponseStatusException(SERVICE_UNAVAILABLE,"Spring 격리 채점 환경을 활성화하세요.");
  if(!slot.tryAcquire())throw new ResponseStatusException(TOO_MANY_REQUESTS,"Spring 채점 진행 중");
  String name="spring-study-judge-"+UUID.randomUUID();Process child=null;
  try{
   var command=List.of("docker","run","-i","--rm","--pull=never","--name="+name,"--network=none","--read-only","--cap-drop=ALL","--security-opt=no-new-privileges","--pids-limit=192","--memory=1200m","--memory-swap=1200m","--cpus=2","--user=65534:65534","--tmpfs=/tmp:rw,nosuid,nodev,size=256m",IMAGE,mode.name());
   child=new ProcessBuilder(command).redirectErrorStream(true).start();final Process process=child;
   var input=new FutureTask<Void>(()->{try(var stream=process.getOutputStream()){stream.write(encode(files));}return null;});
   var output=new FutureTask<byte[]>(()->process.getInputStream().readNBytes(OUTPUT_LIMIT+1));
   Thread.ofVirtual().start(input);Thread.ofVirtual().start(output);
   long deadline=System.nanoTime()+Duration.ofSeconds(90).toNanos();
   try{
    var bytes=output.get(Math.max(1,deadline-System.nanoTime()),TimeUnit.NANOSECONDS);
    if(bytes.length>OUTPUT_LIMIT){process.destroyForcibly();return new Run("EXECUTION_ERROR",0,0,"출력 제한 초과. 채점 결과를 저장하지 않았습니다.");}
    if(!process.waitFor(Math.max(1,deadline-System.nanoTime()),TimeUnit.NANOSECONDS))throw new TimeoutException();
    if(process.exitValue()>=125&&process.exitValue()<=127)throw unavailable();
    if(process.exitValue()!=0)return new Run("EXECUTION_ERROR",0,0,"격리 실행이 중단되었습니다. 채점하지 않았습니다.");
    input.get(Math.max(1,deadline-System.nanoTime()),TimeUnit.NANOSECONDS);
    return parse(mode,new String(bytes,StandardCharsets.UTF_8));
   }catch(TimeoutException e){process.destroyForcibly();return new Run("EXECUTION_ERROR",0,0,"90초 실행 제한. 환경과 무한 반복 여부를 확인하세요. 채점하지 않았습니다.");}
   catch(ExecutionException e){throw unavailable();}
   finally{input.cancel(true);output.cancel(true);}
  }catch(IOException e){throw unavailable();}
  catch(InterruptedException e){Thread.currentThread().interrupt();throw unavailable();}
  finally{
   if(child!=null&&child.isAlive())child.destroyForcibly();
   try{var cleanup=new ProcessBuilder("docker","rm","-f",name).redirectErrorStream(true).start();if(!cleanup.waitFor(3,TimeUnit.SECONDS))cleanup.destroyForcibly();}
   catch(IOException ignored){}catch(InterruptedException e){Thread.currentThread().interrupt();}
   slot.release();
  }
 }
 static void validate(Map<String,String> files){
  if(files==null||!files.keySet().equals(Set.copyOf(FILES)))throw new ResponseStatusException(BAD_REQUEST,"세 지정 파일만 제출하세요.");
  int total=0;for(String name:FILES){String code=files.get(name);if(code==null||code.isBlank()||code.getBytes(StandardCharsets.UTF_8).length>8000)throw new ResponseStatusException(BAD_REQUEST,"파일별 8KB 이내의 Java 코드를 작성하세요.");total+=code.getBytes(StandardCharsets.UTF_8).length;}
  if(total>20000)throw new ResponseStatusException(BAD_REQUEST,"전체 20KB 이하");
 }
 static byte[] encode(Map<String,String> files){var out=new StringBuilder();for(String name:FILES)out.append(Base64.getEncoder().encodeToString(files.get(name).getBytes(StandardCharsets.UTF_8))).append('\n');return out.toString().getBytes(StandardCharsets.US_ASCII);}
 static Run parse(Mode mode,String raw){
  String[] lines=raw.strip().split("\\R",2),fields=lines[0].split("\\|",-1);
  if(fields.length!=4||!fields[0].equals("RESULT"))throw unavailable();
  int passed,total;try{passed=Integer.parseInt(fields[2]);total=Integer.parseInt(fields[3]);}catch(NumberFormatException e){throw unavailable();}
  String status=fields[1];int expected=mode==Mode.PUBLIC?4:10;
  if(status.equals("PASS")||status.equals("FAIL")){
   if(total!=expected||passed<0||passed>total||status.equals("PASS")!=(passed==total))throw unavailable();
   return new Run(status,passed,total,status.equals("PASS")?"등록된 계약 테스트 통과. 다른 입력과 운영 환경까지 보장하는 것은 아닙니다.":"계약 미통과. HTTP 입력, DB 상태, 재전송, 실패 및 동시성 조건을 확인하세요.");
  }
  if(passed!=0||total!=0)throw unavailable();
  if(status.equals("BUILD_ERROR"))return new Run(status,0,0,mode==Mode.PUBLIC&&lines.length==2?lines[1]:"컴파일 실패. 공개 실행에서 컴파일 진단을 확인하세요.");
  if(status.equals("EXECUTION_ERROR"))return new Run(status,0,0,"테스트 실행 또는 보고서 생성 실패. 코드 및 격리 환경을 확인하세요. 채점하지 않았습니다.");
  throw unavailable();
 }
 private static ResponseStatusException unavailable(){return new ResponseStatusException(SERVICE_UNAVAILABLE,"Spring 채점 이미지 또는 Docker 실행을 확인하세요.");}
 public enum Mode{PUBLIC,FULL}
 public record Run(String status,int passed,int total,String feedback){}
}
