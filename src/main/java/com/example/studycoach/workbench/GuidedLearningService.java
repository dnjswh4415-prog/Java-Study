package com.example.studycoach.workbench;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.*;
import static org.springframework.http.HttpStatus.*;

/** A versioned, deliberately curated learning path. Assessment evidence is not a mastery certificate. */
@Service
public class GuidedLearningService {
 static final String REVISION="transaction-track-v1";
 private static final List<Step> STEPS=List.of(
  new Step("prerequisites","선수 개념 사전 확인","QUIZ","#/books/deep-checked","예외와 원자적 변경의 전제를 확인합니다.","#/adaptive-path/s-transaction"),
  new Step("concept","트랜잭션 원리 학습","REFLECTION","#/spring/transaction","자기 호출·예외 전파·커밋 경계를 읽고 자신의 말로 정리하세요.","#/grounded/SPRING/transaction"),
  new Step("prediction","Spring 동작 예측","SPRING","#/spring/transaction","현재 단계 시작 후 현행 예측 문항을 제출하고 정답을 확인하세요.","#/grounded/SPRING/self-invocation"),
  new Step("implement","예약 API 직접 구현","PROJECT_H2","#/spring-project/reservation-api/H2","전체 H2 계약을 통과해야 합니다. 공개 실행은 증거가 아닙니다.","#/spring/transaction"),
  new Step("mysql","실제 MySQL 롤백·동시성 검증","PROJECT_MYSQL","#/spring-project/reservation-api/MYSQL","같은 예약 과제의 실제 MySQL 전체 계약을 통과하세요. H2를 통과한 파일과 비교해 코드 변경과 DB 차이를 구분하세요.","#/mysql/transaction"),
  new Step("review","잘못된 코드 판별","QUIZ","#/grounded/SPRING/self-invocation","트랜잭션 경계와 동시성 결함을 구별하세요.","#/grounded/MYSQL/lock%20wait%20timeout"),
  new Step("transfer","독립 응용: 좌석 취소","TRANSFER_MYSQL","#/spring-project/seat-cancellation/MYSQL","별도 요구사항의 전체 MySQL 계약을 제출하세요. 외부 도움 여부는 인증하지 않습니다.","#/spring-project/reservation-api/MYSQL"),
  new Step("interview","기술 면접 및 자기평가","INTERVIEW","#/interview/s-transaction","면접의 본답변·꼬리 답변·자기평가를 저장하세요.","#/retention/s-transaction")
 );
 private static final List<Question> PRE=List.of(
  new Question("p1","기본 Spring 롤백 규칙에서 전파된 RuntimeException은 일반적으로 어떻게 처리되나요?",List.of("기본적으로 롤백 대상","항상 커밋","예외 타입과 무관하게 항상 롤백")),
  new Question("p2","재고 차감과 예약 저장을 하나의 원자적 DB 변경으로 처리하는 이유는?",List.of("두 연산의 실행 시간이 같아지기 때문","둘 중 하나가 실패하면 둘 다 반영하지 않기 위해","모든 동시 요청을 자동으로 직렬화하기 위해"))
 );
 private static final List<Question> REVIEW=List.of(
  new Question("r1","같은 객체 내부에서 this.reserve()를 호출합니다. reserve에 @Transactional이 있습니다. 기본 프록시 방식에서 무엇을 확인해야 하나요?",List.of("애너테이션만 있으면 항상 트랜잭션 적용","자기 호출이 프록시를 우회하는지 확인","private으로 바꾸면 자동 해결")),
  new Question("r2","두 요청이 재고 5를 읽고 각각 3을 차감합니다. 읽기와 쓰기가 분리되어 있습니다. 적절한 검증은?",List.of("HTTP 201만 확인","단일 JVM에서 순서대로 호출","실제 DB 경쟁 요청과 조건부 갱신·락·최종 재고 확인"))
 );
 private final JdbcTemplate db;private final ObjectMapper mapper;
 private final String springRevision,reservationRevision,transferRevision;
 private final int reservationTotal,transferTotal;
 public GuidedLearningService(JdbcTemplate db,ObjectMapper mapper)throws IOException{
  this.db=db;this.mapper=mapper;
  try(var in=new ClassPathResource("spring-course/catalog.json").getInputStream()){
   var list=mapper.readTree(in);String revision=null;
   for(var n:list)if(n.path("id").asText().equals("transaction"))revision=n.path("revision").asText();
   springRevision=Objects.requireNonNull(revision,"transaction unit missing");
  }
  try(var in=new ClassPathResource("spring-project/challenge.json").getInputStream()){
   var n=mapper.readTree(in);if(!n.path("id").asText().equals("reservation-api"))throw new IOException("reservation id changed");
   reservationRevision=n.path("revision").asText();reservationTotal=n.path("fullTests").asInt();
  }
  try(var in=new ClassPathResource("spring-project/seat-cancellation.json").getInputStream()){
   var n=mapper.readTree(in);if(!n.path("id").asText().equals("seat-cancellation"))throw new IOException("transfer id changed");
   transferRevision=n.path("revision").asText();transferTotal=n.path("fullTests").asInt();
  }
  if(springRevision.isBlank()||reservationRevision.isBlank()||transferRevision.isBlank()||reservationTotal<=0||transferTotal<=0)throw new IOException("invalid assessment metadata");
 }
 @Transactional(readOnly=true) public List<Summary> history(){
  return db.query("SELECT id,track_revision,status,step_index,created_at FROM guided_learning_sessions ORDER BY created_at DESC,id DESC LIMIT 20",(r,i)->new Summary(r.getString(1),r.getString(2),r.getString(3),r.getInt(4),r.getTimestamp(5).toLocalDateTime().toString()));
 }
 @Transactional public View start(){
  db.queryForObject("SELECT id FROM guided_learning_lock WHERE id=1 FOR UPDATE",Integer.class);
  var active=db.queryForList("SELECT id FROM guided_learning_sessions WHERE status='ACTIVE' ORDER BY created_at DESC",String.class);
  if(!active.isEmpty())return view(load(active.getFirst(),false));
  String id=UUID.randomUUID().toString();
  db.update("INSERT INTO guided_learning_sessions(id,track_revision,status,step_index) VALUES(?,?,'ACTIVE',0)",id,REVISION);
  return view(load(id,false));
 }
 @Transactional(readOnly=true) public View get(String id){return view(load(id,false));}
 @Transactional public View abandon(String id,int expected){
  var row=load(id,true);if(!row.status().equals("ACTIVE")||row.index()!=expected)throw new ResponseStatusException(CONFLICT,"세션 단계가 변경되었습니다.");
  db.update("UPDATE guided_learning_sessions SET status='ABANDONED',closed_at=CURRENT_TIMESTAMP WHERE id=?",id);
  return view(load(id,false));
 }
 @Transactional public View submit(String id,int expected,List<Integer> answers,String note){
  var row=load(id,true);requireActive(row,expected);
  var step=STEPS.get(row.index());Evidence proof;
  if(step.kind().equals("QUIZ")){
   if(answers==null||answers.size()!=2||answers.stream().anyMatch(a->a==null||a<0||a>2))throw new ResponseStatusException(BAD_REQUEST,"두 문항의 답을 선택하세요.");
   boolean pre=row.index()==0;
   List<Integer> keys=pre?List.of(0,1):List.of(1,2);
   int correct=0;for(int i=0;i<2;i++)if(Objects.equals(answers.get(i),keys.get(i)))correct++;
   proof=new Evidence(correct==2?"QUIZ_PASS":"REVISIT",correct==2,"CURATED_QUIZ",null,correct,2,null,correct==2?"고정 문항 통과":"선수 개념 또는 반례를 다시 확인하고 재도전하세요.");
  }else if(step.kind().equals("REFLECTION")){
   if(note==null||note.strip().length()<20||note.length()>2000)throw new ResponseStatusException(BAD_REQUEST,"자기 설명을 20~2000자로 작성하세요.");
   proof=new Evidence("SELF_RECORDED",true,"SELF_REFLECTION",null,null,null,null,note.strip());
  }else{
   proof=observe(row);
  }
  if(proof.outcome().equals("UNOBSERVED"))throw new ResponseStatusException(CONFLICT,"현재 단계 시작 이후의 평가 기록이 없습니다.");
  db.update("INSERT INTO guided_learning_events(session_id,step_index,outcome,evidence_json) VALUES(?,?,?,?)",id,row.index(),proof.outcome(),encode(proof));
  if(proof.eligible()){
   int next=row.index()+1;
   db.update("UPDATE guided_learning_sessions SET step_index=?,entered_at=CURRENT_TIMESTAMP,status=?,closed_at=CASE WHEN ?=8 THEN CURRENT_TIMESTAMP ELSE NULL END WHERE id=?",next,next==8?"COMPLETE":"ACTIVE",next,id);
  }
  return view(load(id,false));
 }
 private Evidence observe(Row row){
  if(row.index()==2){
   return db.query("SELECT id,is_correct,created_at FROM spring_course_attempts WHERE unit_id='transaction' AND revision=? AND created_at>=? ORDER BY created_at DESC,id DESC LIMIT 1",
    (r,i)->new Evidence(r.getBoolean(2)?"PREDICTION_PASS":"REVISIT",r.getBoolean(2),"SPRING_PREDICTION",r.getString(1),r.getBoolean(2)?1:0,1,r.getTimestamp(3).toLocalDateTime().toString(),"현행 문항의 마지막 예측 결과"),springRevision,row.entered()).stream().findFirst().orElseGet(GuidedLearningService::missing);
  }
  if(Set.of(3,4,6).contains(row.index())){
   boolean transfer=row.index()==6;String engine=row.index()==3?"H2":"MYSQL";
   String challenge=transfer?"seat-cancellation":"reservation-api",rev=transfer?transferRevision:reservationRevision;
   int total=transfer?transferTotal:reservationTotal;
   return db.query("SELECT id,result,passed,total,created_at FROM spring_project_attempts WHERE challenge_id=? AND revision=? AND engine=? AND created_at>=? AND (training_context=\'STANDALONE\' OR ?=FALSE) ORDER BY created_at DESC,id DESC LIMIT 1",
    (r,i)->{
     String result=r.getString(2);boolean pass=result.equals("PASS")&&r.getInt(3)==total&&r.getInt(4)==total;
     return new Evidence(pass?"CONTRACT_PASS":Set.of("PASS","FAIL").contains(result)?"REVISIT":"EXECUTION_UNCONFIRMED",pass,"PROJECT_"+engine,r.getString(1),r.getInt(3),r.getInt(4),r.getTimestamp(5).toLocalDateTime().toString(),"저장된 전체 계약 결과: "+result+" · "+challenge+" · "+rev);
    },challenge,rev,engine,row.entered(),transfer).stream().findFirst().orElseGet(GuidedLearningService::missing);
  }
  if(row.index()==7){
   return db.query("SELECT id,review_rating,accuracy,reasoning,application_score,verification,assessed_at FROM adaptive_interviews WHERE node_id='s-transaction' AND status='DONE' AND created_at>=? AND assessed_at>=? ORDER BY assessed_at DESC,id DESC LIMIT 1",
    (r,i)->new Evidence("SELF_ASSESSED",true,"INTERVIEW_SELF",r.getString(1),null,null,r.getTimestamp(7).toLocalDateTime().toString(),"자기평가 "+r.getString(2)+" · 정확성 "+r.getInt(3)+" · 이유 "+r.getInt(4)+" · 적용 "+r.getInt(5)+" · 검증 "+r.getInt(6)),row.entered(),row.entered()).stream().findFirst().orElseGet(GuidedLearningService::missing);
  }
  return missing();
 }
 private static Evidence missing(){return new Evidence("UNOBSERVED",false,"NONE",null,null,null,null,"해당 단계 시작 이후 현재 버전의 평가 기록이 없습니다.");}
 private Map<String,String> projectFiles(String id, String engine) {
  var sources=db.query("SELECT source_json FROM spring_project_attempts WHERE id=? AND challenge_id='reservation-api' AND revision=? AND engine=?",
    (rs,i)->rs.getString(1),id,reservationRevision,engine);
  if(sources.size()!=1)return null;
  try {
   var files=new LinkedHashMap<String,String>();
   var tree=mapper.readTree(sources.getFirst());
   if(tree==null||!tree.isObject()||tree.size()!=SpringProjectRunner.FILES.size())return null;
   for(String name:SpringProjectRunner.FILES){
    var value=tree.path(name);
    if(!value.isTextual()||value.asText().isBlank())return null;
    files.put(name,value.asText());
   }
   return files;
  }catch(IOException e){return null;}
 }

 private String compareSources(List<Event> events, Evidence current) {
  Evidence h2=null, mysql=null;
  for(var event:events){
   if(event.stepIndex()==3 && event.evidence().eligible())h2=event.evidence();
   if(event.stepIndex()==4)mysql=event.evidence();
  }
  if(current!=null && "PROJECT_MYSQL".equals(current.mode()))mysql=current;
  if(h2==null||mysql==null)return null;
  var left=projectFiles(h2.recordId(),"H2");
  var right=projectFiles(mysql.recordId(),"MYSQL");
  if(left==null||right==null)return "저장된 세 파일을 확인할 수 없어 코드 비교를 보류했습니다.";
  if(ProgressiveProjectService.sourceHash(left).equals(ProgressiveProjectService.sourceHash(right)))
   return "예약 API의 H2 통과본과 MySQL 제출본 세 파일이 같습니다. 테스트 결과와 실행 환경은 별도로 확인하세요.";
  var changed=SpringProjectRunner.FILES.stream().filter(name->!left.get(name).equals(right.get(name))).toList();
  return "H2 통과본과 다른 파일은 "+String.join(", ",changed)+"입니다. 공백도 비교합니다. 같은 코드로 두 DB에서 재검증한 뒤 원인을 판단하세요.";
 }

 private View view(Row row){
  boolean compatible=row.revision().equals(REVISION);
  Step current=compatible&&row.status().equals("ACTIVE")?STEPS.get(row.index()):null;
  List<Question> questions=current!=null&&current.kind().equals("QUIZ")?(row.index()==0?PRE:REVIEW):List.of();
  var events=db.query("SELECT step_index,evidence_json,created_at FROM guided_learning_events WHERE session_id=? ORDER BY id",(r,i)->new Event(r.getInt(1),decode(r.getString(2)),r.getTimestamp(3).toLocalDateTime().toString()),row.id());
  var observation=current!=null&& !Set.of("QUIZ","REFLECTION").contains(current.kind())?observe(row):null;
  return new View(row.id(),row.revision(),row.status(),row.index(),row.entered().toString(),compatible?STEPS:List.of(),current,questions,observation,events,compatible?compareSources(events,observation):null,
    "고정된 8단계 과정입니다. 자기 설명·면접 자기평가는 객관적 채점과 구분됩니다. 실행 실패나 기록 없음은 통과가 아니며, 세션 완료는 숙련도 인증이 아닙니다. AI 자동 호출 없음.");
 }
 private void requireActive(Row row,int expected){
  if(!row.status().equals("ACTIVE")||row.index()!=expected)throw new ResponseStatusException(CONFLICT,"세션 단계가 변경되었습니다. 다시 조회하세요.");
  if(!row.revision().equals(REVISION))throw new ResponseStatusException(CONFLICT,"학습 과정 버전 변경");
 }
 private Row load(String id,boolean lock){
  return db.query("SELECT id,track_revision,status,step_index,entered_at FROM guided_learning_sessions WHERE id=?"+(lock?" FOR UPDATE":""),(r,i)->new Row(r.getString(1),r.getString(2),r.getString(3),r.getInt(4),r.getTimestamp(5).toLocalDateTime()),id).stream().findFirst().orElseThrow(()->new ResponseStatusException(NOT_FOUND));
 }
 private String encode(Evidence e){try{return mapper.writeValueAsString(e);}catch(Exception ex){throw new IllegalStateException(ex);}}
 private Evidence decode(String s){try{return mapper.readValue(s,Evidence.class);}catch(Exception ex){throw new IllegalStateException(ex);}}
 private record Row(String id,String revision,String status,int index,LocalDateTime entered){}
 public record Step(String id,String title,String kind,String href,String instruction,String remediation){}
 public record Question(String id,String prompt,List<String> choices){}
 public record Evidence(String outcome,boolean eligible,String mode,String recordId,Integer passed,Integer total,String observedAt,String detail){}
 public record Event(int stepIndex,Evidence evidence,String at){}
 public record Summary(String id,String revision,String status,int stepIndex,String createdAt){}
 public record View(String id,String revision,String status,int stepIndex,String enteredAt,List<Step> steps,Step current,List<Question> questions,Evidence observation,List<Event> events,String sourceComparison,String notice){}
}
