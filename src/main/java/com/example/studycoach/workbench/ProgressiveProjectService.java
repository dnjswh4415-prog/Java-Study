package com.example.studycoach.workbench;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;
import static org.springframework.http.HttpStatus.*;

/** Local, explicit training checkpoints over immutable existing full submission records. */
@Service
public class ProgressiveProjectService {
 static final String REVISION="reservation-evolution-v1";
 private final JdbcTemplate db;
 private final ObjectMapper mapper;
 private final List<Stage> stages;

 public ProgressiveProjectService(JdbcTemplate db,ObjectMapper mapper)throws IOException {
  this.db=db;this.mapper=mapper;
  var base=metadata("challenge","reservation-api");
  var evolved=metadata("seat-cancellation","seat-cancellation");
  stages=List.of(
   new Stage("V1-H2","V1 · 예약 API 구현",base.id(),base.revision(),"H2",base.total(),"예약 생성·재고·멱등성·롤백 계약을 구현하고 전체 테스트를 통과하세요."),
   new Stage("V1-MYSQL","V1 · 실제 MySQL 재검증",base.id(),base.revision(),"MYSQL",base.total(),"직전 H2에서 통과한 세 파일과 정확히 같은 코드를 실제 MySQL에서 제출하세요."),
   new Stage("V2-H2","V2 · 좌석 취소 요구사항 추가",evolved.id(),evolved.revision(),"H2",evolved.total(),"V1을 참고하여 예약 API의 새 경로, 취소 상태, 재고 복구와 취소 키 재사용 금지 계약으로 변경하세요."),
   new Stage("V2-MYSQL","V2 · 실제 MySQL 재검증",evolved.id(),evolved.revision(),"MYSQL",evolved.total(),"V2 H2 전체 계약을 통과한 세 파일과 동일한 코드로 MySQL 전체 계약을 검증하세요.")
  );
 }
 private Metadata metadata(String file,String id)throws IOException{
  try(var in=new ClassPathResource("spring-project/"+file+".json").getInputStream()){
   var n=mapper.readTree(in);
   if(!id.equals(n.path("id").asText())||n.path("revision").asText().isBlank()||n.path("fullTests").asInt()<=0)throw new IOException("Invalid project metadata "+id);
   return new Metadata(id,n.path("revision").asText(),n.path("fullTests").asInt());
  }
 }
 @Transactional(readOnly=true) public List<Summary> history(){
  return db.query("SELECT id,track_revision,status,stage,started_at FROM progressive_project_sessions ORDER BY started_at DESC,id DESC LIMIT 20",
   (r,i)->new Summary(r.getString(1),r.getString(2),r.getString(3),r.getInt(4),r.getTimestamp(5).toLocalDateTime().toString()));
 }
 @Transactional public View start(){
  db.queryForObject("SELECT id FROM progressive_project_lock WHERE id=1 FOR UPDATE",Integer.class);
  var active=db.queryForList("SELECT id FROM progressive_project_sessions WHERE status='ACTIVE' ORDER BY started_at DESC",String.class);
  if(!active.isEmpty())return view(load(active.getFirst(),false));
  String id=UUID.randomUUID().toString();
  db.update("INSERT INTO progressive_project_sessions(id,track_revision,status,stage) VALUES(?,?,'ACTIVE',0)",id,REVISION);
  return view(load(id,false));
 }
 @Transactional(readOnly=true) public View get(String id){return view(load(id,false));}
 @Transactional public View abandon(String id,int expected,long checkpoint){
  var row=load(id,true);
  require(row,expected,checkpoint,false);
  db.update("UPDATE progressive_project_sessions SET status='ABANDONED',closed_at=CURRENT_TIMESTAMP WHERE id=?",id);
  return view(load(id,false));
 }
 @Transactional public View accept(String id,int expected,long checkpoint,String attemptId,boolean replaceH2){
  var row=load(id,true);require(row,expected,checkpoint,true);
  int stage=row.stage();
  if(replaceH2&&(stage!=1&&stage!=3))throw new ResponseStatusException(BAD_REQUEST,"H2 기준 갱신은 MySQL 단계에서만 가능합니다.");
  int acceptedStage=replaceH2?stage-1:stage;
  Stage target=stages.get(acceptedStage);
  Attempt a=attempt(attemptId);
  if(!matches(a,target,row.entered())||!pass(a,target))throw new ResponseStatusException(CONFLICT,"현재 단계 이후 해당 버전·DB의 전체 통과 제출이 필요합니다.");
  var events=events(id);
  String hash=hash(a.source());
  if(!replaceH2&&stage%2==1){
   var prior=lastFor(events,stage-1);
   if(prior==null||!prior.sourceHash().equals(hash))throw new ResponseStatusException(CONFLICT,"H2와 MySQL 코드가 다릅니다. 변경 코드의 H2 전체 통과 기록으로 기준을 갱신하세요.");
  }
  if(acceptedStage==2){
   var base=lastFor(events,1);
   if(base==null||base.sourceHash().equals(hash))throw new ResponseStatusException(CONFLICT,"V2는 V1과 다른 코드의 제출이 필요합니다.");
  }
  if(events.stream().anyMatch(e->e.attemptId().equals(attemptId)))throw new ResponseStatusException(CONFLICT,"이미 사용한 제출입니다.");
  db.update("INSERT INTO progressive_project_events(session_id,stage,attempt_id,source_hash) VALUES(?,?,?,?)",id,acceptedStage,attemptId,hash);
  int next=replaceH2?stage:stage+1;
  db.update("UPDATE progressive_project_sessions SET stage=?,entered_at=CURRENT_TIMESTAMP,status=?,closed_at=CASE WHEN ?=4 THEN CURRENT_TIMESTAMP ELSE NULL END WHERE id=?",
   next,next==4?"COMPLETE":"ACTIVE",next,id);
  return view(load(id,false));
 }
 private void require(Row row,int expected,long checkpoint,boolean currentRevision){
  var history=events(row.id());
  long latest=history.isEmpty()?0:history.getLast().id();
  if(!row.status().equals("ACTIVE")||row.stage()!=expected||latest!=checkpoint)throw new ResponseStatusException(CONFLICT,"단계 또는 기준 코드가 변경되었습니다. 다시 조회하세요.");
  if(currentRevision&&!REVISION.equals(row.revision()))throw new ResponseStatusException(CONFLICT,"과정 버전 변경");
 }
 private View view(Row row){
  var events=events(row.id());
  long checkpoint=events.isEmpty()?0:events.getLast().id();
  boolean compatible=REVISION.equals(row.revision());
  Stage current=compatible&&row.status().equals("ACTIVE")?stages.get(row.stage()):null;
  var last=events.isEmpty()?null:events.getLast();
  var anchor=current!=null&&row.stage()%2==1?lastFor(events,row.stage()-1):null;
  List<Candidate> candidates=current==null?List.of():candidates(current,row.entered(),anchor);
  List<Candidate> replacements=anchor==null?List.of():candidates(stages.get(row.stage()-1),row.entered(),null);
  String href=current==null?null:"#/spring-project/"+current.challengeId()+"/"+current.engine()+(last==null?"/-":"/"+last.attemptId());
  return new View(row.id(),row.revision(),row.status(),row.stage(),checkpoint,row.entered().toString(),compatible?stages:List.of(),current,href,anchor,candidates,replacements,events,
   "동일 코드 확인은 세 파일의 내용에 대한 SHA-256 비교입니다. V2는 기존 별도 취소 과제를 이용한 요구사항 전환 훈련이며 V1 API의 호환성이나 코드 계보를 증명하지 않습니다. 자동 채점·AI 호출 없음.");
 }
 private List<Candidate> candidates(Stage target,LocalDateTime entered,Event anchor){
  return db.query("SELECT id,challenge_id,revision,engine,result,passed,total,source_json,created_at FROM spring_project_attempts WHERE challenge_id=? AND revision=? AND engine=? AND created_at>=? ORDER BY created_at DESC,id DESC LIMIT 30",
   (r,i)->{
    var a=readAttempt(r);
    String hash=hash(a.source());
    return new Candidate(a.id(),a.result(),a.passed(),a.total(),a.at().toString(),hash,pass(a,target),anchor==null||anchor.sourceHash().equals(hash));
   },target.challengeId(),target.revision(),target.engine(),entered);
 }
 private Attempt attempt(String id){
  return db.query("SELECT id,challenge_id,revision,engine,result,passed,total,source_json,created_at FROM spring_project_attempts WHERE id=?",
   (r,i)->readAttempt(r),id).stream().findFirst().orElseThrow(()->new ResponseStatusException(NOT_FOUND,"제출 기록 없음"));
 }
 private static Attempt readAttempt(java.sql.ResultSet r)throws java.sql.SQLException{
  return new Attempt(r.getString(1),r.getString(2),r.getString(3),r.getString(4),r.getString(5),r.getInt(6),r.getInt(7),r.getString(8),r.getTimestamp(9).toLocalDateTime());
 }
 private static boolean matches(Attempt a,Stage s,LocalDateTime entered){
  return a.challenge().equals(s.challengeId())&&a.revision().equals(s.revision())&&a.engine().equals(s.engine())&&!a.at().isBefore(entered);
 }
 private static boolean pass(Attempt a,Stage s){return a.result().equals("PASS")&&a.passed()==s.total()&&a.total()==s.total();}
 private String hash(String source){
  try{
   Map<String,String> files=mapper.readValue(source,new TypeReference<Map<String,String>>(){});
   return sourceHash(files);
  }catch(IOException|IllegalArgumentException ex){throw new ResponseStatusException(CONFLICT,"저장된 코드 형식이 올바르지 않습니다.");}
 }
 static String sourceHash(Map<String,String> files){
  if(files==null||!files.keySet().equals(Set.copyOf(SpringProjectRunner.FILES)))throw new IllegalArgumentException("files");
  try{
   var digest=MessageDigest.getInstance("SHA-256");
   for(String name:SpringProjectRunner.FILES){
    String code=files.get(name);if(code==null)throw new IllegalArgumentException("null code");
    byte[] bytes=code.getBytes(StandardCharsets.UTF_8);
    digest.update(ByteBuffer.allocate(4).putInt(bytes.length).array());digest.update(bytes);
   }
   return HexFormat.of().formatHex(digest.digest());
  }catch(NoSuchAlgorithmException ex){throw new IllegalStateException(ex);}
 }
 private List<Event> events(String id){
  return db.query("SELECT e.id,e.stage,e.attempt_id,e.source_hash,e.created_at,a.challenge_id,a.revision,a.engine,a.passed,a.total FROM progressive_project_events e JOIN spring_project_attempts a ON a.id=e.attempt_id WHERE e.session_id=? ORDER BY e.id",
   (r,i)->new Event(r.getLong(1),r.getInt(2),r.getString(3),r.getString(4),r.getTimestamp(5).toLocalDateTime().toString(),r.getString(6),r.getString(7),r.getString(8),r.getInt(9),r.getInt(10)),id);
 }
 private static Event lastFor(List<Event> events,int stage){return events.reversed().stream().filter(e->e.stage()==stage).findFirst().orElse(null);}
 private Row load(String id,boolean lock){
  return db.query("SELECT id,track_revision,status,stage,entered_at FROM progressive_project_sessions WHERE id=?"+(lock?" FOR UPDATE":""),(r,i)->new Row(r.getString(1),r.getString(2),r.getString(3),r.getInt(4),r.getTimestamp(5).toLocalDateTime()),id).stream().findFirst().orElseThrow(()->new ResponseStatusException(NOT_FOUND));
 }
 private record Metadata(String id,String revision,int total){}
 private record Row(String id,String revision,String status,int stage,LocalDateTime entered){}
 private record Attempt(String id,String challenge,String revision,String engine,String result,int passed,int total,String source,LocalDateTime at){}
 public record Stage(String id,String title,String challengeId,String revision,String engine,int total,String instruction){}
 public record Event(long id,int stage,String attemptId,String sourceHash,String acceptedAt,String challengeId,String revision,String engine,int passed,int total){}
 public record Candidate(String attemptId,String status,int passed,int total,String at,String sourceHash,boolean fullPass,boolean sameCode){}
 public record Summary(String id,String revision,String status,int stage,String startedAt){}
 public record View(String id,String revision,String status,int stage,long checkpoint,String enteredAt,List<Stage> stages,Stage current,String href,Event baseline,List<Candidate> candidates,List<Candidate> replacements,List<Event> events,String notice){}
}
