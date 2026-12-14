package com.example.studycoach.workbench;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.time.*;
import java.util.*;
import static org.springframework.http.HttpStatus.*;
@Service
public class AdaptiveInterviewService {
 private final JdbcTemplate db;private final ObjectMapper mapper;private final AdaptivePathService paths;private final GroundedLearningSearch evidence;
 private final List<Case> bank;
 private final WorkbenchCatalog lessons;
 public AdaptiveInterviewService(JdbcTemplate db,ObjectMapper mapper,AdaptivePathService paths,GroundedLearningSearch evidence,WorkbenchCatalog lessons)throws IOException{
  this.lessons=lessons;
  this.db=db;this.mapper=mapper;this.paths=paths;this.evidence=evidence;
  try(var in=new ClassPathResource("adaptive-interview/cases.json").getInputStream()){bank=List.copyOf(mapper.readValue(in,new TypeReference<List<Case>>(){}));}
  if(bank.stream().map(Case::id).distinct().count()!=bank.size()||bank.stream().anyMatch(c->c.sourceIds().isEmpty()||c.sourceIds().stream().anyMatch(id->evidence.card(id).isEmpty())))throw new IllegalStateException("invalid interview bank");
 }
 List<Case> bank(){return bank;}
 public List<History> history(){return db.query("SELECT id,case_id,node_id,title,domain,status,created_at,review_rating FROM adaptive_interviews ORDER BY created_at DESC,id DESC LIMIT 50",(rs,n)->new History(rs.getString(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getString(5),rs.getString(6),rs.getTimestamp(7).toLocalDateTime().toString(),rs.getString(8)));}
 public Catalog catalog(){
  var priority=new HashMap<String,AdaptivePathService.Target>();for(var t:paths.catalog().targets())priority.put(t.id(),t);
  var dates=new HashMap<String,LocalDate>();db.query("SELECT case_id,due_date FROM adaptive_interview_reviews",rs->{dates.put(rs.getString(1),rs.getDate(2).toLocalDate());});
  var today=LocalDate.now();
  var options=bank.stream().map(c->{var t=priority.get(c.nodeId());var due=dates.get(c.id());return new Option(c.id(),c.nodeId(),c.title(),c.domain(),t==null?"UNOBSERVED":t.status(),t==null?3:t.priority(),due==null?null:due.toString(),due!=null&&!due.isAfter(today));})
   .sorted(Comparator.comparing(Option::due).reversed().thenComparingInt(Option::priority).thenComparing(o->o.dueDate()!=null).thenComparing(Option::id)).toList();
  return new Catalog(options,history(),"기한 도래 및 학습 취약 개념 우선. 자기평가는 실력 인증이 아닙니다.");
 }
 @Transactional public Session start(String domain,String caseId){
  if(!Set.of("ALL","JAVA","SPRING","MYSQL","H2","PROJECT").contains(domain))throw bad();
  var options=catalog().options().stream().filter(o->domain.equals("ALL")||o.domain().equals(domain)).filter(o->caseId==null||caseId.isBlank()||o.id().equals(caseId)).toList();
  if(options.isEmpty())throw new ResponseStatusException(NOT_FOUND);
  var opt=options.getFirst();var c=bank.stream().filter(x->x.id().equals(opt.id())).findFirst().orElseThrow();String id=UUID.randomUUID().toString();
  db.update("INSERT INTO adaptive_interviews(id,case_id,node_id,title,domain,snapshot,status) VALUES(?,?,?,?,?,?,'QUESTION')",id,c.id(),c.nodeId(),c.title(),c.domain(),encode(c));return session(id);
 }
 private String encode(Object value){try{return mapper.writeValueAsString(value);}catch(IOException e){throw new IllegalStateException(e);}}
 private Case decode(String value){try{return mapper.readValue(value,Case.class);}catch(IOException e){throw new IllegalStateException(e);}}
 private Row row(String id,boolean lock){
  var rows=db.query("SELECT * FROM adaptive_interviews WHERE id=?"+(lock?" FOR UPDATE":""),(r,n)->new Row(r.getString("id"),decode(r.getString("snapshot")),r.getString("status"),r.getString("answer"),r.getString("confidence"),r.getString("followup"),r.getString("followup_reference"),r.getString("followup_answer"),r.getObject("accuracy",Integer.class),r.getObject("reasoning",Integer.class),r.getObject("application_score",Integer.class),r.getObject("verification",Integer.class),r.getString("review_rating")),id);
  if(rows.isEmpty())throw new ResponseStatusException(NOT_FOUND);return rows.getFirst();
 }
 @Transactional(readOnly=true) public Session session(String id){
  var r=row(id,false);var c=r.c();boolean revealed=Set.of("REVIEW","DONE").contains(r.status());
  return new Session(r.id(),c.id(),c.nodeId(),c.domain(),c.title(),r.status(),c.question(),r.answer(),r.confidence(),r.followup(),r.followupAnswer(),revealed?c.reference():null,revealed?r.followupReference():null,revealed?c.why():null,revealed?c.application():null,revealed?c.aiEra():null,revealed?c.sourceIds().stream().map(x->evidence.card(x).orElseThrow()).toList():List.of(),r.accuracy(),r.reasoning(),r.applicationScore(),r.verification(),r.rating(),db.queryForObject("SELECT followup_origin FROM adaptive_interviews WHERE id=?",String.class,id),lessons.predictionCode(c.nodeId(),c.question()));
 }
 @Transactional public Session answer(String id,String answer,String confidence){
  if(answer==null||answer.isBlank()||answer.length()>3000||!Set.of("LOW","HIGH").contains(confidence))throw bad();
  var r=row(id,true);if(!r.status().equals("QUESTION"))throw conflict();
  var c=r.c();boolean low=confidence.equals("LOW")||Set.of("모름","모르겠습니다","잘 모르겠습니다","모르겠어요","모르겠음").contains(answer.strip().replaceAll("[.!?。]+$",""));
  db.update("UPDATE adaptive_interviews SET answer=?,confidence=?,followup=?,followup_reference=?,status='FOLLOWUP' WHERE id=?",answer.strip(),confidence,low?c.foundation():c.followup(),low?c.foundationReference():c.followupReference(),id);
  return session(id);
 }
 @Transactional public boolean replaceFollowup(String id,String question,String reference){
  var r=row(id,true);if(!r.status().equals("FOLLOWUP")||r.followupAnswer()!=null)return false;
  return db.update("UPDATE adaptive_interviews SET followup=?,followup_reference=?,followup_origin='AI' WHERE id=? AND status='FOLLOWUP'",question,reference,id)==1;
 }
 @Transactional public Session followup(String id,String answer,String expectedQuestion){
  if(answer==null||answer.isBlank()||answer.length()>3000)throw bad();
  var r=row(id,true);if(!r.status().equals("FOLLOWUP")||!Objects.equals(r.followup(),expectedQuestion))throw conflict();
  db.update("UPDATE adaptive_interviews SET followup_answer=?,status='REVIEW' WHERE id=?",answer.strip(),id);return session(id);
 }
 @Transactional public Session assess(String id,int accuracy,int reasoning,int application,int verification){
  for(int n:new int[]{accuracy,reasoning,application,verification})if(n<0||n>2)throw bad();
  db.queryForObject("SELECT id FROM adaptive_interview_lock WHERE id=1 FOR UPDATE",Integer.class);
  var r=row(id,true);if(!r.status().equals("REVIEW"))throw conflict();
  String rating=accuracy==0||reasoning==0?"AGAIN":accuracy+reasoning+application+verification<7?"HARD":"GOOD";
  var today=LocalDate.now();var c=r.c();
  var old=db.query("SELECT due_date,attempts,last_review FROM adaptive_interview_reviews WHERE case_id=?",(rs,n)->new Due(rs.getDate(1).toLocalDate(),rs.getInt(2),rs.getDate(3).toLocalDate()),c.id());
  var due=today.plusDays(rating.equals("GOOD")?3:1);
  if(!old.isEmpty()&&rating.equals("GOOD")&&(today.isBefore(old.getFirst().due())||!today.isAfter(old.getFirst().last())))due=old.getFirst().due();
  if(old.isEmpty())db.update("INSERT INTO adaptive_interview_reviews(case_id,node_id,title,due_date,attempts,last_review,rating) VALUES(?,?,?,?,1,?,?)",c.id(),c.nodeId(),c.title(),due,today,rating);
  else db.update("UPDATE adaptive_interview_reviews SET due_date=?,attempts=attempts+1,last_review=?,rating=? WHERE case_id=?",due,today,rating,c.id());
  db.update("UPDATE adaptive_interviews SET accuracy=?,reasoning=?,application_score=?,verification=?,review_rating=?,assessed_at=CURRENT_TIMESTAMP,status='DONE' WHERE id=?",accuracy,reasoning,application,verification,rating,id);
  return session(id);
 }
 private static ResponseStatusException bad(){return new ResponseStatusException(BAD_REQUEST);}
 private static ResponseStatusException conflict(){return new ResponseStatusException(CONFLICT,"면접 단계가 변경되었습니다. 다시 열어 주세요.");}
 private record Due(LocalDate due,int attempts,LocalDate last){}
 private record Row(String id,Case c,String status,String answer,String confidence,String followup,String followupReference,String followupAnswer,Integer accuracy,Integer reasoning,Integer applicationScore,Integer verification,String rating){}
 public record Case(String id,String nodeId,String domain,String title,String question,String reference,String followup,String followupReference,String foundation,String foundationReference,String why,String application,String aiEra,List<String> sourceIds,String revision){}
 public record Option(String id,String nodeId,String title,String domain,String learningStatus,int priority,String dueDate,boolean due){}
 public record Catalog(List<Option> options,List<History> history,String notice){}
 public record History(String id,String caseId,String nodeId,String title,String domain,String status,String createdAt,String rating){}
 public record Session(String id,String caseId,String nodeId,String domain,String title,String status,String question,String answer,String confidence,String followup,String followupAnswer,String reference,String followupReference,String why,String application,String aiEra,List<GroundedLearningSearch.Card> sources,Integer accuracy,Integer reasoning,Integer applicationScore,Integer verification,String rating,String followupOrigin,String example){}
}
