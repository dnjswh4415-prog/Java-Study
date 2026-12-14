package com.example.studycoach.workbench;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.time.*;
import java.util.*;
import static org.springframework.http.HttpStatus.BAD_REQUEST;

/** Comparable current-revision observations, not a mastery score or causal estimate. */
@Service
public class LearningOutcomeService {
 private static final List<String> MODES=List.of("JAVA_CODING","H2_CODING","SPRING_PREDICTION","MYSQL_EXECUTION","RETENTION_SELF","RETENTION_AI_ASSISTED","PROJECT_H2","PROJECT_MYSQL","BLANK_EXAM","INDEPENDENT_H2","INDEPENDENT_MYSQL","EVOLUTION_H2","EVOLUTION_MYSQL");
 private final JdbcTemplate db;
 private final ObjectMapper mapper;
 private final Map<Long,WorkbenchCatalog.Task> tasks=new HashMap<>();
 private final Map<String,String> versions=new HashMap<>();
 public LearningOutcomeService(JdbcTemplate db,ObjectMapper mapper,WorkbenchCatalog catalog,RetentionService retention)throws IOException{
  this.db=db;this.mapper=mapper;
  for(var t:catalog.publicCatalog().tasks())tasks.put(t.id(),t);
  for(var c:retention.cards())versions.put("retention:"+c.id(),c.revision());
  for(String course:List.of("spring","mysql","blank")){
   String file=course.equals("blank")?"blank-exam/tasks.json":course+"-course/catalog.json";
   try(var in=new ClassPathResource(file).getInputStream()){
    for(var n:mapper.readTree(in))versions.put(course+":"+n.path("id").asText(),n.path("revision").asText());
   }
  }
  versions.put("project:reservation-api","spring-project-v1");
  versions.put("project:coupon-claim","coupon-v1");
  versions.put("project:bundle-reservation","bundle-v1");
  versions.put("project:seat-cancellation","seat-v1");
 }
 @Transactional(readOnly=true)
 public Report compare(int days){
  if(!Set.of(7,14,28).contains(days))throw new ResponseStatusException(BAD_REQUEST,"기간 7/14/28일");
  LocalDate today=LocalDate.now(),end=today.plusDays(1),split=end.minusDays(days),start=split.minusDays(days);
  var rows=new ArrayList<Observation>();
  var from=start.atStartOfDay();var to=end.atStartOfDay();
  db.query("SELECT task_id,task_snapshot,passed_tests,total_tests,created_at FROM workbench_submissions WHERE created_at>=? AND created_at<? ORDER BY created_at,id",rs->{
   var task=tasks.get(rs.getLong(1));if(task==null)return;
   String revision;
   try{revision=mapper.readTree(rs.getString(2)).path("revision").asText();}catch(Exception e){return;}
   if(!task.revision().equals(revision)||rs.getInt(4)<=0)return;
   rows.add(new Observation(task.language().equals("SQL")?"H2_CODING":"JAVA_CODING",Long.toString(task.id()),rs.getTimestamp(5).toLocalDateTime(),rs.getInt(3)==rs.getInt(4)));
  },from,to);
  for(String course:List.of("spring","mysql")){
   String ok=course.equals("spring")?"is_correct":"(total>0 AND passed=total)";
   db.query("SELECT unit_id,revision,"+ok+",created_at FROM "+course+"_course_attempts WHERE created_at>=? AND created_at<? ORDER BY created_at,id",rs->{
    if(current(course,rs.getString(1),rs.getString(2)))rows.add(new Observation(course.equals("spring")?"SPRING_PREDICTION":"MYSQL_EXECUTION",rs.getString(1),rs.getTimestamp(4).toLocalDateTime(),rs.getBoolean(3)));
   },from,to);
  }
  db.query("SELECT card_id,revision,rating,rating_origin,assessed_at FROM retention_items WHERE assessed_at>=? AND assessed_at<? AND rating IS NOT NULL ORDER BY assessed_at,session_id,position",rs->{
   if(!current("retention",rs.getString(1),rs.getString(2)))return;
   String mode=switch(rs.getString(4)){case "SELF"->"RETENTION_SELF";case "AI_CONSERVATIVE"->"RETENTION_AI_ASSISTED";default->null;};
   if(mode!=null)rows.add(new Observation(mode,rs.getString(1),rs.getTimestamp(5).toLocalDateTime(),rs.getString(3).equals("GOOD")));
  },from,to);
  db.query("SELECT challenge_id,revision,engine,result,created_at,training_context FROM spring_project_attempts WHERE created_at>=? AND created_at<? ORDER BY created_at,id",rs->{
   String engine=rs.getString(3),id=rs.getString(1);
   if(current("project",id,rs.getString(2))&&Set.of("H2","MYSQL").contains(engine))
    rows.add(new Observation((SpringProjectRunner.independent(id)&&rs.getString(6).equals("STANDALONE")?"INDEPENDENT_":"PROJECT_")+engine,id,rs.getTimestamp(5).toLocalDateTime(),rs.getString(4).equals("PASS")));
  },from,to);
  db.query("SELECT task_id,revision,passed,total,created_at FROM blank_exam_attempts WHERE created_at>=? AND created_at<? ORDER BY created_at,id",rs->{
   if(current("blank",rs.getString(1),rs.getString(2))&&rs.getInt(4)>0)rows.add(new Observation("BLANK_EXAM",rs.getString(1),rs.getTimestamp(5).toLocalDateTime(),rs.getInt(3)==rs.getInt(4)));
  },from,to);
  db.query("SELECT stage,engine,result,created_at FROM commerce_evolution_v5_all_attempts WHERE ((stage BETWEEN 1 AND 3 AND revision=?) OR (stage=4 AND revision=?) OR (stage=5 AND revision=?)) AND created_at>=? AND created_at<? ORDER BY created_at,id",rs->{
   String engine=rs.getString(2);
   if(Set.of("H2","MYSQL").contains(engine))rows.add(new Observation("EVOLUTION_"+engine,"V"+rs.getInt(1),rs.getTimestamp(4).toLocalDateTime(),rs.getString(3).equals("PASS")));
  },CommerceEvolutionRunner.REVISION,CommerceEvolutionRunner.V4_REVISION,CommerceEvolutionRunner.V5_REVISION,from,to);
  return new Report(start.toString(),split.minusDays(1).toString(),split.toString(),today.toString(),days,
    MODES.stream().map(mode->compareMode(mode,rows,split.atStartOfDay())).toList(),firstExams(),
    "각 기간의 같은 현행 버전 문항별 마지막 결과를 비교합니다. 공통 문항이 없으면 변화는 미측정입니다. 반복 시험은 기억 효과가 있을 수 있고 학습 방식별 인과적 효과나 실무 숙련도는 입증하지 않습니다. 인출 자기평가와 AI 보조 평가는 별도입니다. 연속 프로젝트로 표시된 취소 과제는 일반 프로젝트 학습으로 분류합니다. 연속 Commerce 훈련은 DB별 별도 모드로 비교하며 독립 시험이 아닙니다. 오늘은 아직 진행 중인 날짜입니다.");
 }
 private boolean current(String type,String id,String rev){return Objects.equals(versions.get(type+":"+id),rev)&&rev!=null;}
 private List<FirstExam> firstExams(){
  var result=new LinkedHashMap<String,FirstExam>();
  db.query("SELECT task_id,revision,passed,total,created_at FROM blank_exam_attempts ORDER BY created_at,id",rs->{
   String id=rs.getString(1);if(current("blank",id,rs.getString(2)))
    result.putIfAbsent("blank:"+id,new FirstExam("BLANK_EXAM",id,rs.getInt(3),rs.getInt(4),rs.getTimestamp(5).toLocalDateTime().toString(),null));
  });
  var attempts=new ArrayList<TransferEvidence.Attempt>();
  db.query("""
    SELECT id,challenge_id,revision,engine,passed,total,created_at,training_context
    FROM spring_project_attempts
    WHERE challenge_id IN ('seat-cancellation','bundle-reservation')
    ORDER BY created_at,id
    """,rs->{
   String challenge=rs.getString("challenge_id"),engine=rs.getString("engine");
   if(current("project",challenge,rs.getString("revision"))&&Set.of("H2","MYSQL").contains(engine))
    attempts.add(new TransferEvidence.Attempt(rs.getString("id"),challenge,engine,rs.getString("training_context"),
      rs.getInt("passed"),rs.getInt("total"),rs.getTimestamp("created_at").toLocalDateTime()));
  });
  for(var attempt:attempts){
   if(!"STANDALONE".equals(attempt.context()))continue;
   result.computeIfAbsent(attempt.challenge()+":"+attempt.engine(),unused->new FirstExam(
     "INDEPENDENT_"+attempt.engine(),attempt.challenge(),attempt.passed(),attempt.total(),attempt.at().toString(),
     TransferEvidence.compare(attempt,attempts,id->db.queryForObject(
       "SELECT case_json FROM spring_project_attempts WHERE id=?",String.class,id),mapper)));
  }
  return List.copyOf(result.values());
 }
 static Mode compareMode(String mode,List<Observation> rows,LocalDateTime split){
  var previous=new HashMap<String,Observation>();var recent=new HashMap<String,Observation>();
  long previousEvents=0,recentEvents=0;
  for(var r:rows){
   if(!r.mode().equals(mode))continue;
   boolean old=r.at().isBefore(split);
   var map=old?previous:recent;if(old)previousEvents++;else recentEvents++;
   var existing=map.get(r.item());if(existing==null||!r.at().isBefore(existing.at()))map.put(r.item(),r);
  }
  var shared=new HashSet<>(previous.keySet());shared.retainAll(recent.keySet());
  int before=0,after=0,improved=0,regressed=0;
  for(String id:shared){
   boolean a=previous.get(id).pass(),b=recent.get(id).pass();
   if(a)before++;if(b)after++;if(!a&&b)improved++;if(a&&!b)regressed++;
  }
  return new Mode(mode,previousEvents,recentEvents,previous.size(),recent.size(),shared.size(),before,after,improved,regressed,
    shared.isEmpty()?null:100.0*(after-before)/shared.size());
 }
 record Observation(String mode,String item,LocalDateTime at,boolean pass){}
 public record Mode(String mode,long previousAttempts,long recentAttempts,int previousItems,int recentItems,int pairedItems,int beforePass,int afterPass,int improved,int regressed,Double changePercentagePoints){}
 public record FirstExam(String mode,String item,int passed,int total,String at,TransferEvidence.Comparison comparison){}
 public record Report(String previousStart,String previousEnd,String recentStart,String recentEnd,int days,List<Mode> modes,List<FirstExam> firstExams,String notice){}
}
