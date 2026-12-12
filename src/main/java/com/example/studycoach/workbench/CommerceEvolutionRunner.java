package com.example.studycoach.workbench;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import static org.springframework.http.HttpStatus.*;

/** Only fixed offline lab image, no host mounts or learner build scripts. */
@Component
public class CommerceEvolutionRunner {
 static final String IMAGE="java-study-commerce-evolution:1.2.0";
 static final String REVISION="commerce-evolution-v3-r1";
 static final String V4_REVISION="commerce-evolution-v4-r1";
 static final String V5_REVISION="commerce-evolution-v5-r1";
 static String revision(int stage){total(stage);return stage==5?V5_REVISION:stage==4?V4_REVISION:REVISION;}
 static List<String> cases(int stage){return CASES.subList(0,total(stage));}
 private static final List<String> CASES=List.of("activeProductsAreSortedAndPageIsStable","detailHasExactPublicValues","inactiveAndUnknownAreNotFound","invalidPaginationIsBadRequest","emptyPageReturnsEmptyArray",
  "registrationStoresBcryptNotPlaintext","canonicalEmailCannotRegisterTwice","correctPasswordAndNormalizedEmailAuthenticate","incorrectAndMissingUserAreRejected","invalidRegistrationDoesNotPersist","simultaneousRegistrationHasExactlyOneWinner",
  "issuedTokenIdentifiesAuthenticatedMember","anonymousAndMalformedTokenAreRejected","badCredentialsCannotIssueToken","registeredUserCannotEscalateToAdmin","signedAdminFixtureCanAccessAdmin","expiredWrongIssuerAndMissingExpiryAreRejected","modifiedSignatureIsRejected",
  "multiItemOrderPersistsAndDeductsStock","serverPriceOverridesClientAndSnapshotSurvivesPriceChange","insufficientSecondItemRollsBackFirstDeduction","invalidItemsNeverChangeStock","inactiveOrUnknownProductsCannotBeOrdered","anonymousOrderRequestsAreRejected","onlyOwnerCanReadOrderAndMissingOrderReturns404","exactStockThenSoldOutIsConsistent",
  "simultaneousDistinctOrdersNeverOversell","sameKeyConcurrentRequestsCreateExactlyOneOrder","sequentialReplayReturnsOriginalOrderEvenWhenSoldOut","changedPayloadWithSameKeyIsConflict","keysAreScopedToMemberAndCaseSensitive","failedOrderDoesNotConsumeKeyOrStock","oppositeItemOrderUsesConsistentLockOrderAndCanonicalReplay","invalidKeyAndLegacyUnkeyedContractStayDistinct");
 private final boolean enabled;
 private final Semaphore slot=new Semaphore(1);
 public CommerceEvolutionRunner(@Value("${coach.commerce-evolution.enabled:false}") boolean enabled){this.enabled=enabled;}
 public boolean enabled(){return enabled;}
 static int total(int stage){return switch(stage){case 1->5;case 2->11;case 3->18;case 4->26;case 5->34;default->throw new ResponseStatusException(BAD_REQUEST,"Invalid stage");};}
 static void validate(Map<String,String> files){
  if(files==null||files.isEmpty()||files.size()>30)throw new ResponseStatusException(BAD_REQUEST,"1–30 Java files");
  int bytes=0;
  for(var e:files.entrySet()){
   if(e.getKey()==null||!e.getKey().matches("[A-Za-z][A-Za-z0-9]{0,63}\\.java")||e.getValue()==null||e.getValue().isBlank())throw new ResponseStatusException(BAD_REQUEST,"Invalid Java file");
   int length=e.getValue().getBytes(StandardCharsets.UTF_8).length;
   if(length>16000)throw new ResponseStatusException(BAD_REQUEST,"File limit 16KB");bytes+=length;
  }
  if(bytes>120000)throw new ResponseStatusException(BAD_REQUEST,"Total limit 120KB");
 }
 static String hash(Map<String,String> files){
  validate(files);
  try{
   var md=MessageDigest.getInstance("SHA-256");
   for(var e:new TreeMap<>(files).entrySet()){
    md.update(e.getKey().getBytes(StandardCharsets.UTF_8));md.update((byte)0);
    byte[] bytes=e.getValue().getBytes(StandardCharsets.UTF_8);
    md.update(java.nio.ByteBuffer.allocate(4).putInt(bytes.length).array());md.update(bytes);
   }
   return HexFormat.of().formatHex(md.digest());
  }catch(Exception e){throw new IllegalStateException(e);}
 }
 public Run run(int stage,String engine,Map<String,String> files){
  total(stage);validate(files);
  if(!Set.of("H2","MYSQL").contains(engine))throw new ResponseStatusException(BAD_REQUEST);
  if(!enabled)throw unavailable();
  if(!slot.tryAcquire())throw new ResponseStatusException(TOO_MANY_REQUESTS);
  String name="evolution-judge-"+UUID.randomUUID();Process child=null;SpringProjectMysql mysql=null;
  try{
   var command=new ArrayList<>(List.of("docker","run","-i","--rm","--pull=never","--name="+name,"--read-only","--cap-drop=ALL","--security-opt=no-new-privileges","--pids-limit=192","--memory=1500m","--memory-swap=1500m","--cpus=2","--user=65534:65534","--tmpfs=/tmp:rw,nosuid,nodev,size=256m"));
   if(engine.equals("MYSQL")){mysql=SpringProjectMysql.start();command.addAll(mysql.arguments());command.add("--env=EVOLUTION_MYSQL=true");command.add("--env=EVOLUTION_JUDGE_MYSQL=true");}
   else command.add("--network=none");
   command.addAll(List.of(IMAGE,Integer.toString(stage)));
   child=new ProcessBuilder(command).redirectErrorStream(true).start();final Process process=child;
   var in=new FutureTask<Void>(()->{try(var out=process.getOutputStream()){for(var e:new TreeMap<>(files).entrySet())out.write((e.getKey()+" "+Base64.getEncoder().encodeToString(e.getValue().getBytes(StandardCharsets.UTF_8))+"\n").getBytes(StandardCharsets.US_ASCII));}return null;});
   var out=new FutureTask<byte[]>(()->process.getInputStream().readNBytes(8193));
   Thread.ofVirtual().start(in);Thread.ofVirtual().start(out);
   long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(120);
   try{
    var bytes=out.get(Math.max(1,deadline-System.nanoTime()),TimeUnit.NANOSECONDS);
    if(bytes.length>8192)return new Run("EXECUTION_ERROR",0,0,List.of());
    if(!process.waitFor(Math.max(1,deadline-System.nanoTime()),TimeUnit.NANOSECONDS))throw new TimeoutException();
    if(process.exitValue()>=125&&process.exitValue()<=127)throw unavailable();
    if(process.exitValue()!=0)return new Run("EXECUTION_ERROR",0,0,List.of());
    in.get(Math.max(1,deadline-System.nanoTime()),TimeUnit.NANOSECONDS);
    return parse(stage,new String(bytes,StandardCharsets.UTF_8));
   }catch(TimeoutException e){return new Run("EXECUTION_ERROR",0,0,List.of());}
   catch(ExecutionException e){throw unavailable();}
   finally{in.cancel(true);out.cancel(true);}
  }catch(IOException e){throw unavailable();}catch(InterruptedException e){Thread.currentThread().interrupt();throw unavailable();}
  finally{
   if(child!=null&&child.isAlive())child.destroyForcibly();
   try{var p=new ProcessBuilder("docker","rm","-f",name).redirectErrorStream(true).start();if(!p.waitFor(3,TimeUnit.SECONDS))p.destroyForcibly();}
   catch(IOException ignored){}catch(InterruptedException e){Thread.currentThread().interrupt();}
   try{if(mysql!=null)mysql.close();}finally{slot.release();}
  }
 }
 static Run parse(int stage,String raw){
  int expected=total(stage);
  var lines=raw.strip().split("\\R");var fields=lines[0].split("\\|",-1);
  if(fields.length!=4||!fields[0].equals("RESULT"))throw unavailable();
  try{
   String status=fields[1];int passed=Integer.parseInt(fields[2]),total=Integer.parseInt(fields[3]);
   if(Set.of("BUILD_ERROR","EXECUTION_ERROR").contains(status)&&passed==0&&total==0&&lines.length==1)return new Run(status,0,0,List.of());
   if(!Set.of("PASS","FAIL").contains(status)||total!=expected||passed<0||passed>total||status.equals("PASS")!=(passed==total)||lines.length!=total+1)throw unavailable();
   var cases=new ArrayList<CaseResult>();var seen=new HashSet<String>();
   for(int i=1;i<lines.length;i++){
    var f=lines[i].split("\\|",-1);
    if(f.length!=3||!f[0].equals("CASE")||!CASES.subList(0,expected).contains(f[1])||!seen.add(f[1])||!Set.of("PASS","FAIL","ERROR").contains(f[2]))throw unavailable();
    cases.add(new CaseResult(f[1],f[2]));
   }
   if(cases.stream().filter(x->x.status().equals("PASS")).count()!=passed)throw unavailable();
   return new Run(status,passed,total,List.copyOf(cases));
  }catch(NumberFormatException e){throw unavailable();}
 }
 private static ResponseStatusException unavailable(){return new ResponseStatusException(SERVICE_UNAVAILABLE,"Commerce isolated judge unavailable");}
 public record CaseResult(String id,String status){}
 public record Run(String status,int passed,int total,List<CaseResult> cases){}
}
