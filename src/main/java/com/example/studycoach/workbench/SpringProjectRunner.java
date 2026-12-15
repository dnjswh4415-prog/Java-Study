package com.example.studycoach.workbench;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Function;
import static org.springframework.http.HttpStatus.*;
/** Fixed project and test image; learner code is never compiled or executed in the app JVM. */
@Component
public class SpringProjectRunner {
 public static final List<String> FILES=List.of("ReservationController.java","ReservationService.java","ProductRepository.java");
 public static final String IMAGE="java-study-spring-judge:1.1.0";
 static boolean independent(String id){return "seat-cancellation".equals(id)||"bundle-reservation".equals(id);}
 static final Map<String,List<Check>> CHECKS=Map.ofEntries(
 Map.entry("bundle-reservation",List.of(
  new Check("pairPersists","두 상품의 예약과 응답","예약 ID와 각 상품의 수량 확인"),
  new Check("rejectSameProduct","같은 상품 거절","두 상품 ID의 관계 확인"),
  new Check("rejectMalformed","입력 범위","누락과 허용 문자 확인"),
  new Check("acceptLimits","허용 경계","최대 길이와 수량 확인"),
  new Check("absentProduct","없는 상품","오류 응답과 상태 확인"),
  new Check("partialStockFailure","한쪽 재고 부족","두 상품과 재시도 확인"),
  new Check("reverseReplay","역순 재전송","기존 예약과 수량 확인"),
  new Check("changedQuantity","수량 변경 충돌","같은 키의 응답 확인"),
  new Check("overlappingPair","일부 상품이 같은 묶음","상품 조합별 요청 확인"),
  new Check("auditRollback","감사 실패 후 상태","실패 후 재고와 재시도 확인"),
  new Check("simultaneousReplay","동시 중복 요청","동시 실행 후 중복 여부 확인"),
  new Check("simultaneousScarcity","동시 초과 예약","성공 수와 잔여 수량 확인"))),
 Map.entry("reservation-api",List.of(new Check("createsAndPersistsReservation","정상 생성","HTTP 201, 반환 DTO와 DB 상태 비교"),new Check("invalidInputDoesNotMutate","입력 검증","잘못된 수량의 400과 DB 변경 없음"),new Check("missingProductIsNotFound","없는 상품","404와 오류 코드 매핑"),new Check("insufficientStockDoesNotMutate","재고 부족","409 및 상태 보존"),new Check("missingAndInvalidFieldsAreRejected","누락·범위","null, 형식, 최대 범위"),new Check("retryReturnsSameReservationEvenAfterStockIsGone","멱등 재전송","이전 요청 확인과 재고 검사 순서"),new Check("changedPayloadConflictsAndKeyIsScopedToProduct","키 충돌·범위","동일 키 다른 요청과 상품별 범위"),new Check("downstreamFailureRollsBackBothWrites","롤백","예외 이후 두 DB 변경 확인"),new Check("concurrentDifferentRequestsCannotOversell","동시 초과 판매","읽기·변경의 원자성과 잠금 범위"),new Check("concurrentSameRequestIsAppliedOnce","동시 중복 요청","동일 요청의 원자적 확인과 저장"))),
Map.entry("coupon-claim",List.of(new Check("issueOne","정상 발급","반환 수량과 남은 수량"),new Check("rejectsMultiQuantity","수량 제한","정확히 한 개만 허용"),new Check("rejectsInvalidCustomer","고객 키 형식","고객 키 입력 계약"),new Check("soldOut","소진","재고 부족 오류"),new Check("onePerCustomerEvenWhenSoldOut","중복 발급","소진 후 기존 발급 반환"),new Check("customerCanClaimDifferentCampaigns","캠페인별 범위","고객 키의 캠페인별 범위"),new Check("concurrencyOneCustomer","동시 발급","한 번만 차감"),new Check("unknownCampaign","없는 캠페인","404와 데이터 변경 없음"))),
Map.entry("seat-cancellation",List.of(new Check("bookingPersists","예약 생성","예약 성공과 좌석 감소"),new Check("cancellationRestoresCapacity","취소 상태","취소 후 상태와 좌석 수"),new Check("unknownReservation","없는 예약","404와 좌석 보존"),new Check("invalidBooking","입력 오류","잘못된 수량의 400"),new Check("cancellationReplayDoesNotRestoreTwice","반복 취소","반복 요청 복원 한 번"),new Check("cancelledKeyCannotReopen","취소 키 재사용","상태 전이 정책"),new Check("differentProductDoesNotCancel","예약 범위","다른 상품 상태 보존"),new Check("auditFailureRollsBackCancellation","취소 롤백","예외 후 상태와 수량의 원자성"),new Check("concurrentCancelsRestoreExactlyOnce","동시 취소","동시 복원 한 번"),new Check("concurrentDuplicateBookingsApplyOnce","동시 예약","중복 예약 방지"))));
 private static final int OUTPUT_LIMIT=4096;
 private final boolean enabled;
 private final Semaphore slot=new Semaphore(1);
 public SpringProjectRunner(@Value("${coach.spring-project.enabled:false}") boolean enabled){this.enabled=enabled;}
 public boolean enabled(){return enabled;}
 public Run run(Mode mode,Map<String,String> files){return run("reservation-api",Engine.H2,mode,files);}
 public Run run(String challenge,Engine engine,Mode mode,Map<String,String> files){
  if(challenge==null||!CHECKS.containsKey(challenge)||engine==null||mode==null)throw new ResponseStatusException(BAD_REQUEST);
  if(independent(challenge)&&mode==Mode.PUBLIC)throw new ResponseStatusException(BAD_REQUEST);
  validate(files);
  var args=List.of(challenge.equals("bundle-reservation")?"java-study-spring-judge:1.2.0":IMAGE,mode.name(),challenge);
  return isolated(engine,args,encode(files),raw->{
   var result=parse(challenge,mode,raw);
   if(Set.of("PASS","FAIL").contains(result.status())&&result.cases().size()!=result.total())throw unavailable();
   return result;
  },message->new Run("EXECUTION_ERROR",0,0,message));
 }

 LockerLab.Report locker(LockerLab.Job job){
  return isolated(Engine.H2,List.of("--entrypoint=/bin/bash","java-study-spring-judge:1.2.0","-c",LockerLab.SCRIPT),
      job.input(),job::parse,message->LockerLab.Report.unscored());
 }

 private <T> T isolated(Engine engine,List<String> args,byte[] payload,Function<String,T> parseReport,Function<String,T> interrupted){
  if(!enabled)throw new ResponseStatusException(SERVICE_UNAVAILABLE,"Spring 격리 채점 환경을 활성화하세요.");
  if(!slot.tryAcquire())throw new ResponseStatusException(TOO_MANY_REQUESTS,"Spring 채점 진행 중");
  String name="spring-study-judge-"+UUID.randomUUID();Process child=null;SpringProjectMysql mysql=null;
  try{
   var command=new ArrayList<>(List.of("docker","run","-i","--rm","--pull=never","--name="+name,"--read-only","--cap-drop=ALL","--security-opt=no-new-privileges","--pids-limit=192","--memory=1200m","--memory-swap=1200m","--cpus=2","--user=65534:65534","--tmpfs=/tmp:rw,nosuid,nodev,size=256m"));
   if(engine==Engine.MYSQL){mysql=SpringProjectMysql.start();command.addAll(mysql.arguments());}else command.add("--network=none");
   command.add("--env=SPRINGLAB_EXPECTED_ENGINE="+engine.name());
   command.addAll(args);
   child=new ProcessBuilder(command).redirectErrorStream(true).start();final Process process=child;
   var input=new FutureTask<Void>(()->{try(var stream=process.getOutputStream()){stream.write(payload);}return null;});
   var output=new FutureTask<byte[]>(()->process.getInputStream().readNBytes(OUTPUT_LIMIT+1));
   Thread.ofVirtual().start(input);Thread.ofVirtual().start(output);
   long deadline=System.nanoTime()+Duration.ofSeconds(90).toNanos();
   try{
    var bytes=output.get(Math.max(1,deadline-System.nanoTime()),TimeUnit.NANOSECONDS);
    if(bytes.length>OUTPUT_LIMIT){process.destroyForcibly();return interrupted.apply("출력 제한 초과. 채점 결과를 저장하지 않았습니다.");}
    if(!process.waitFor(Math.max(1,deadline-System.nanoTime()),TimeUnit.NANOSECONDS))throw new TimeoutException();
    if(process.exitValue()>=125&&process.exitValue()<=127)throw unavailable();
    if(process.exitValue()!=0)return interrupted.apply("격리 실행이 중단되었습니다. 채점하지 않았습니다.");
    input.get(Math.max(1,deadline-System.nanoTime()),TimeUnit.NANOSECONDS);
    return parseReport.apply(new String(bytes,StandardCharsets.UTF_8));
   }catch(TimeoutException e){process.destroyForcibly();return interrupted.apply("90초 실행 제한. 환경과 무한 반복 여부를 확인하세요. 채점하지 않았습니다.");}
   catch(ExecutionException e){throw unavailable();}
   finally{input.cancel(true);output.cancel(true);}
  }catch(IOException e){throw unavailable();}
  catch(InterruptedException e){Thread.currentThread().interrupt();throw unavailable();}
  finally{
   if(child!=null&&child.isAlive())child.destroyForcibly();
   try{var cleanup=new ProcessBuilder("docker","rm","-f",name).redirectErrorStream(true).start();if(!cleanup.waitFor(3,TimeUnit.SECONDS))cleanup.destroyForcibly();}
   catch(IOException ignored){}catch(InterruptedException e){Thread.currentThread().interrupt();}
   try{if(mysql!=null)mysql.close();}finally{slot.release();}
  }
 }
 static void validate(Map<String,String> files){
  if(files==null||!files.keySet().equals(Set.copyOf(FILES)))throw new ResponseStatusException(BAD_REQUEST,"세 지정 파일만 제출하세요.");
  int total=0;for(String name:FILES){String code=files.get(name);if(code==null||code.isBlank()||code.getBytes(StandardCharsets.UTF_8).length>8000)throw new ResponseStatusException(BAD_REQUEST,"파일별 8KB 이내의 Java 코드를 작성하세요.");total+=code.getBytes(StandardCharsets.UTF_8).length;}
  if(total>20000)throw new ResponseStatusException(BAD_REQUEST,"전체 20KB 이하");
 }
 static byte[] encode(Map<String,String> files){var out=new StringBuilder();for(String name:FILES)out.append(Base64.getEncoder().encodeToString(files.get(name).getBytes(StandardCharsets.UTF_8))).append('\n');return out.toString().getBytes(StandardCharsets.US_ASCII);}
 static Run parse(Mode mode,String raw){return parse("reservation-api",mode,raw);}
 static Run parse(String challenge,Mode mode,String raw){
  String[] lines=raw.strip().split("\\R",2),fields=lines[0].split("\\|",-1);
  if(fields.length!=4||!fields[0].equals("RESULT"))throw unavailable();
  int passed,total;try{passed=Integer.parseInt(fields[2]);total=Integer.parseInt(fields[3]);}catch(NumberFormatException e){throw unavailable();}
  String status=fields[1];var checks=CHECKS.get(challenge);if(checks==null)throw unavailable();int expected=mode==Mode.PUBLIC?4:checks.size();
  if(status.equals("PASS")||status.equals("FAIL")){
   if(total!=expected||passed<0||passed>total||status.equals("PASS")!=(passed==total))throw unavailable();
   var expectedChecks=checks.subList(0,expected);var outcomes=new ArrayList<CaseResult>();
   if(lines.length==2){var seen=new HashSet<String>();for(String line:lines[1].split("\\R")){var p=line.split("\\|",-1);if(p.length!=3||!p[0].equals("CASE")||!seen.add(p[1])||!Set.of("PASS","FAIL","ERROR").contains(p[2]))throw unavailable();var check=expectedChecks.stream().filter(c->c.id().equals(p[1])).findFirst().orElseThrow(SpringProjectRunner::unavailable);outcomes.add(new CaseResult(check.id(),check.label(),p[2],p[2].equals("PASS")?"계약 통과":check.hint()));}if(outcomes.size()!=expected||outcomes.stream().filter(c->c.status().equals("PASS")).count()!=passed)throw unavailable();}
   return new Run(status,passed,total,status.equals("PASS")?"등록된 계약 테스트 통과. 다른 입력과 운영 환경까지 보장하는 것은 아닙니다.":"계약 미통과. 아래 항목과 관련 조건을 확인하세요.",List.copyOf(outcomes));
  }
  if(passed!=0||total!=0)throw unavailable();
  if(status.equals("BUILD_ERROR")){
   if(mode==Mode.PUBLIC&&lines.length==2)return new Run(status,0,0,lines[1]);
   if(mode==Mode.FULL&&lines.length==2){
    var match=java.util.regex.Pattern.compile("SOURCE\\|([A-Za-z]+\\.java)\\|([1-9][0-9]{0,3})\\|([1-9][0-9]{0,4})").matcher(lines[1]);
    if(match.matches()&&FILES.contains(match.group(1))){
     var location=new Location(match.group(1),Integer.parseInt(match.group(2)),Integer.parseInt(match.group(3)));
     return new Run(status,0,0,"컴파일 실패. 표시된 위치와 바로 앞 문장을 확인하세요.",List.of(),location);
    }
   }
   String feedback=independent(challenge)
     ?"컴파일 실패. 위치를 확인하지 못했습니다. 세 파일의 패키지와 클래스 선언, 제공된 메서드 계약을 확인한 뒤 다시 제출하세요."
     :"컴파일 실패. 공개 실행에서 컴파일 진단을 확인하세요.";
   return new Run(status,0,0,feedback);
  }
  if(status.equals("EXECUTION_ERROR"))return new Run(status,0,0,"테스트 실행 또는 보고서 생성 실패. 코드 및 격리 환경을 확인하세요. 채점하지 않았습니다.");
  throw unavailable();
 }
 private static ResponseStatusException unavailable(){return new ResponseStatusException(SERVICE_UNAVAILABLE,"Spring 채점 이미지 또는 Docker 실행을 확인하세요.");}
 public enum Mode{PUBLIC,FULL}
 public enum Engine{H2,MYSQL}
 record Check(String id,String label,String hint){}
 public record CaseResult(String id,String label,String status,String hint){}
 public record Location(String file,int line,int column) {}
 public record Run(String status,int passed,int total,String feedback,List<CaseResult> cases,Location location){
  public Run(String status,int passed,int total,String feedback,List<CaseResult> cases){
   this(status,passed,total,feedback,cases,null);
  }
  public Run(String status,int passed,int total,String feedback){this(status,passed,total,feedback,List.of());}
 }
}
