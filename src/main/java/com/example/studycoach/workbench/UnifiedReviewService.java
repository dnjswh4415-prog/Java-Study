package com.example.studycoach.workbench;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.io.IOException;
import java.time.*;
import java.util.*;

@Service
public class UnifiedReviewService {
 private final JdbcTemplate jdbc;
 private final WorkbenchCatalog catalog;
 private final List<Metadata> metadata;
 private final RetentionService retention;
 public UnifiedReviewService(JdbcTemplate jdbc,WorkbenchCatalog catalog,ObjectMapper mapper,RetentionService retention)throws IOException{
  this.jdbc=jdbc;this.catalog=catalog;this.retention=retention;
  var list=new ArrayList<Metadata>();
  for(String course:List.of("spring","mysql")){
   try(var in=new ClassPathResource(course+"-course/catalog.json").getInputStream()){
    for(JsonNode n:mapper.readTree(in))list.add(new Metadata(course,n.path("id").asText(),n.path("revision").asText(),n.path("title").asText(),n.path("whyLearn").asText(),n.path("application").asText(),n.path("aiEra").asText()));
   }
  }
  metadata=List.copyOf(list);
 }
 public List<CourseRecord> courseRecords(){
  var map=new LinkedHashMap<String,State>();
  for(var m:metadata)map.put(m.course()+":"+m.id(),new State(m));
  for(String course:List.of("spring","mysql")){
   String table=course+"_course_";
   jdbc.query("SELECT unit_id FROM "+table+"reading",rs->{var s=map.get(course+":"+rs.getString(1));if(s!=null)s.read=true;});
   String correct=course.equals("spring")?"is_correct":"(total>0 AND passed=total)";
   jdbc.query("SELECT unit_id,revision,created_at,"+correct+" AS ok FROM "+table+"attempts ORDER BY created_at,id",rs->{
    var s=map.get(course+":"+rs.getString("unit_id"));
    if(s!=null&&s.m.revision().equals(rs.getString("revision")))s.add(rs.getTimestamp("created_at").toLocalDateTime(),rs.getBoolean("ok"));
   });
  }
  return map.values().stream().map(State::record).toList();
 }
 @Transactional(readOnly=true)
 public List<Entry> reviews(){
  var now=LocalDateTime.now();var rows=new ArrayList<Entry>();
  jdbc.query("SELECT s.question_id,q.prompt,s.next_review_at,(SELECT COUNT(*) FROM attempts a WHERE a.question_id=s.question_id) attempts FROM review_schedules s JOIN questions q ON q.id=s.question_id",rs->{
   var due=rs.getTimestamp("next_review_at").toLocalDateTime();
   rows.add(new Entry("PRACTICE",Long.toString(rs.getLong(1)),rs.getString("prompt"),"/index.html?practice="+rs.getLong(1),due.toString(),!due.isAfter(now),rs.getLong("attempts"),"객관식 복습 일정"));
  });
  jdbc.query("SELECT s.question_id,q.title,s.next_review_at,(SELECT COUNT(*) FROM recall_sessions a WHERE a.question_id=s.question_id AND a.assessed_at IS NOT NULL) attempts FROM recall_review_schedules s JOIN recall_questions q ON q.id=s.question_id",rs->{
   var due=rs.getTimestamp("next_review_at").toLocalDateTime();
   rows.add(new Entry("RECALL",Long.toString(rs.getLong(1)),rs.getString("title"),"/recall.html?questionId="+rs.getLong(1),due.toString(),!due.isAfter(now),rs.getLong("attempts"),"인출 자기평가 일정"));
  });
  jdbc.query("SELECT task_id,due_date,(SELECT COUNT(*) FROM workbench_submissions a WHERE a.task_id=r.task_id) attempts FROM workbench_reviews r",rs->{
   long id=rs.getLong("task_id");var task=catalog.publicCatalog().tasks().stream().filter(t->t.id()==id).findFirst().orElse(null);
   if(task==null)return;
   var due=rs.getDate("due_date").toLocalDate().atStartOfDay();
   rows.add(new Entry("CODING",Long.toString(id),task.title(),"#/practice/"+id,due.toString(),!due.isAfter(now),rs.getLong("attempts"),"Java/H2 코딩 복습 일정"));
  });
  for(var r:courseRecords())if(r.events()>0){
   var due=r.dueDate().atStartOfDay();var m=r.meta();
   rows.add(new Entry(m.course().equals("spring")?"SPRING":"MYSQL",m.id(),m.title(),"#/"+m.course()+"/"+m.id(),due.toString(),!due.isAfter(now),r.events(),r.correct()?"최근 통과/정답":"최근 다시 확인"));
  }
  var schedules=retention.schedules();
  for(var c:retention.cards()){var s=schedules.get(c.id());if(s!=null){var due=s.due().atStartOfDay();rows.add(new Entry("RETENTION",c.id(),c.title()+" · "+c.kind(),"#/retention/"+c.nodeId(),due.toString(),!due.isAfter(now),s.attempts(),"장기 인출 자기평가"));}}
  jdbc.query("SELECT * FROM adaptive_interview_reviews",rs->{var due=rs.getDate("due_date").toLocalDate().atStartOfDay();rows.add(new Entry("INTERVIEW",rs.getString("case_id"),rs.getString("title"),"#/interview/"+rs.getString("case_id"),due.toString(),!due.isAfter(now),rs.getInt("attempts"),"기술 면접 자기평가 · "+rs.getString("rating")));});
  for(var projectMeta:List.of(new Metadata("spring-project","reservation-api","spring-project-v1","재고 예약 API","","",""),new Metadata("spring-project","coupon-claim","coupon-v1","쿠폰 발급 API","","",""),new Metadata("spring-project","bundle-reservation","bundle-v1","두 상품 묶음 예약 API","","",""),new Metadata("spring-project","seat-cancellation","seat-v1","좌석 취소 응용 시험","","",""))){
   for(String engine:List.of("H2","MYSQL")){
    var project=new State(projectMeta);
    jdbc.query("SELECT result,created_at FROM spring_project_attempts WHERE challenge_id=? AND revision=? AND engine=? ORDER BY created_at,id",rs->{project.add(rs.getTimestamp("created_at").toLocalDateTime(),rs.getString("result").equals("PASS"));},project.m.id(),project.m.revision(),engine);
    if(project.events>0){var due=project.due.atStartOfDay();rows.add(new Entry("SPRING_PROJECT",project.m.id()+":"+engine,project.m.title()+" · "+engine,"#/spring-project/"+project.m.id()+"/"+engine,due.toString(),!due.isAfter(now),project.events,project.correct?"최근 전체 계약 통과":"최근 전체 계약 다시 확인"));}
   }
  }
  return rows.stream().sorted(Comparator.comparing(Entry::due).reversed().thenComparing(Entry::dueAt).thenComparing(Entry::type).thenComparing(Entry::id)).toList();
 }
 private static class State{
  final Metadata m;boolean read,correct;long events;LocalDateTime at;LocalDate due;
  State(Metadata m){this.m=m;}
  void add(LocalDateTime next,boolean ok){
   events++;at=next;correct=ok;
   LocalDate date=next.toLocalDate(),candidate=date.plusDays(ok?2:1);
   due=due==null||!date.isBefore(due)?candidate:(candidate.isBefore(due)?candidate:due);
  }
  CourseRecord record(){return new CourseRecord(m,read,events,correct,at,due);}
 }
 public record Metadata(String course,String id,String revision,String title,String why,String application,String aiEra){}
 public record CourseRecord(Metadata meta,boolean read,long events,boolean correct,LocalDateTime at,LocalDate dueDate){}
 public record Entry(String type,String id,String title,String href,String dueAt,boolean due,long attempts,String note){}
}
