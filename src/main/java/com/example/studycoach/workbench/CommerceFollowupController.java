package com.example.studycoach.workbench;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.*;
import java.time.*;
import java.util.*;
import static org.springframework.http.HttpStatus.*;

/** Observes real delayed evidence without creating grades or scheduling fake successes. */
@RestController @RequestMapping("/api/workbench/commerce-evolution/followup")
public class CommerceFollowupController {
 private static final int[] DAYS={1,3,7,14,28};
 private static final Set<String> NODES=Set.of("s-transaction","m-transaction","advanced-concurrency");
 private final JdbcTemplate db;private final RetentionService retention;
 public CommerceFollowupController(JdbcTemplate db,RetentionService retention){this.db=db;this.retention=retention;}
 @GetMapping("/{id}") public ResponseEntity<Report> report(@PathVariable String id){
  var rows=db.query("SELECT created_at FROM commerce_evolution_v5_attempts WHERE id=? AND revision=? AND engine='MYSQL' AND result='PASS' AND passed=total AND total=34",(rs,n)->rs.getTimestamp(1).toLocalDateTime(),id,CommerceEvolutionRunner.V5_REVISION);
  if(rows.size()!=1)throw new ResponseStatusException(NOT_FOUND,"V5 MySQL passing submission required");
  var anchor=rows.getFirst();var now=LocalDateTime.now();
  var cards=new HashMap<String,RetentionService.Card>();
  for(var card:retention.cards())if(NODES.contains(card.nodeId()))cards.put(card.id(),card);
  var observations=new ArrayList<Recall>();
  db.query("SELECT card_id,revision,rating,rating_origin,assessed_at FROM retention_items WHERE assessed_at>=? AND assessed_at<=? AND rating IS NOT NULL ORDER BY assessed_at,session_id,position",rs->{
   var c=cards.get(rs.getString(1));if(c==null||!c.revision().equals(rs.getString(2))||!"SELF".equals(rs.getString(4)))return;
   observations.add(new Recall(c.id(),c.nodeId(),c.kind(),rs.getString(3),rs.getTimestamp(5).toLocalDateTime()));
  },anchor,now);
  var exams=new ArrayList<Exam>();
  // First-ever standalone seat-cancellation attempt on each DB, not later improved attempts.
  db.query("SELECT engine,passed,total,created_at FROM spring_project_attempts WHERE challenge_id='seat-cancellation' AND revision='seat-v1' AND training_context='STANDALONE' AND engine IN ('H2','MYSQL') AND result IN ('PASS','FAIL') AND total>0 ORDER BY created_at,id",rs->{
   String engine=rs.getString(1);if(exams.stream().noneMatch(e->e.engine().equals(engine)))exams.add(new Exam(engine,rs.getInt(2),rs.getInt(3),rs.getTimestamp(4).toLocalDateTime()));
  });
  return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new Report(id,anchor,now,windows(anchor,now,observations),List.copyOf(exams),"인출 자기평가와 첫 독립 과제 기록은 별개입니다. 자료 미사용/새 문제 여부와 학습 효과 인과관계를 인증하지 않습니다."));
 }
 static List<Window> windows(LocalDateTime anchor,LocalDateTime now,List<Recall> observations){
  var out=new ArrayList<Window>();
  for(int i=0;i<DAYS.length;i++){
   var start=anchor.plusDays(DAYS[i]);var end=anchor.plusDays(i+1<DAYS.length?DAYS[i+1]:35);
   var first=new LinkedHashMap<String,Recall>();
   observations.stream().filter(r->!r.at().isBefore(start)&&r.at().isBefore(end)&&!r.at().isAfter(now)).sorted(Comparator.comparing(Recall::at)).forEach(r->first.putIfAbsent(r.cardId(),r));
   String status=now.isBefore(start)?"NOT_DUE":!first.isEmpty()?"OBSERVED":now.isBefore(end)?"DUE":"MISSED";
   out.add(new Window(DAYS[i],start,end,status,List.copyOf(first.values())));
  }
  return List.copyOf(out);
 }
 public record Recall(String cardId,String nodeId,String kind,String rating,LocalDateTime at){}
 public record Exam(String engine,int passed,int total,LocalDateTime at){}
 public record Window(int day,LocalDateTime start,LocalDateTime endExclusive,String status,List<Recall> firstSelfRatings){}
 public record Report(String attemptId,LocalDateTime anchor,LocalDateTime asOf,List<Window> windows,List<Exam> firstStandaloneExams,String notice){}
}
