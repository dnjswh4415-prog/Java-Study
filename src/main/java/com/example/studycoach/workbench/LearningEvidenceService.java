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

/** Observational measures; no causal claims, model calls or changes to learning records. */
@Service
public class LearningEvidenceService {
 private final JdbcTemplate db;
 private final Map<String,RetentionService.Card> cards=new HashMap<>();
 private final Map<String,String> examVersions=new HashMap<>();
 public LearningEvidenceService(JdbcTemplate db,ObjectMapper mapper,RetentionService retention)throws IOException{
  this.db=db;
  for(var card:retention.cards())cards.put(card.id(),card);
  try(var in=new ClassPathResource("blank-exam/tasks.json").getInputStream()){
   for(var n:mapper.readTree(in))examVersions.put(n.path("id").asText(),n.path("revision").asText());
  }
 }
 @Transactional(readOnly=true)
 public Report report(int days){
  if(!Set.of(7,14,28).contains(days))throw new ResponseStatusException(BAD_REQUEST,"기간 7/14/28일");
  var now=LocalDateTime.now();var from=now.toLocalDate().minusDays(days-1).atStartOfDay();
  var previous=new HashMap<String,Recall>();
  var buckets=new LinkedHashMap<String,Accumulator>();
  for(String label:List.of("24H_TO_7D","7D_TO_30D","30D_PLUS"))buckets.put(label,new Accumulator());
  // Stream all earlier current-version assessment metadata to establish the immediately preceding observation.
  // Only follow-up observations in the requested window are counted, and only one per card per band (latest).
  db.query("SELECT card_id,revision,rating,rating_origin,assessed_at FROM retention_items WHERE assessed_at<=? AND rating IS NOT NULL ORDER BY assessed_at,session_id,position",rs->{
   var card=cards.get(rs.getString(1));if(card==null||!card.revision().equals(rs.getString(2)))return;
   var current=new Recall(rs.getString(1),rs.getString(3),rs.getString(4),rs.getTimestamp(5).toLocalDateTime());
   var old=previous.put(current.id(),current);
   if(old==null||current.at().isBefore(from)||!old.rating().equals("GOOD")||!old.origin().equals("SELF")||!current.origin().equals("SELF"))return;
   String label=band(Duration.between(old.at(),current.at()));
   if(label!=null)buckets.get(label).latest.put(card.id(),current.rating().equals("GOOD"));
  },now);
  var retention=buckets.entrySet().stream().map(e->e.getValue().view(e.getKey())).toList();
  // The current mistake note is a learner-selected category, not the cause of every historical attempt.
  var mistakes=db.query("""
   SELECT q.id,q.prompt,COALESCE(n.cause,'UNCLASSIFIED') AS cause,
     SUM(CASE WHEN a.is_correct THEN 0 ELSE 1 END) AS wrong,
     COUNT(*) AS attempts
   FROM attempts a JOIN questions q ON q.id=a.question_id
   JOIN question_meta m ON m.question_id=q.id AND m.track='PRACTICE'
   LEFT JOIN mistake_notes n ON n.question_id=q.id
   WHERE a.created_at>=? AND a.created_at<=?
   GROUP BY q.id,q.prompt,n.cause HAVING SUM(CASE WHEN a.is_correct THEN 0 ELSE 1 END)>0
   ORDER BY wrong DESC,q.id
   """,(rs,i)->new Mistake(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getLong(4),rs.getLong(5)),from,now);
  var examRows=db.query("SELECT task_id,revision,passed,total,assistance,reported_minutes,created_at FROM blank_exam_attempts WHERE created_at<=? ORDER BY created_at,id",
    (rs,i)->new Exam(rs.getString(1),rs.getString(2),rs.getInt(3),rs.getInt(4),rs.getString(5),rs.getObject(6,Integer.class),rs.getTimestamp(7).toLocalDateTime()),now);
  // First saved current-revision attempt only, even if earlier than the window. Never promote a retake to first.
  var first=new LinkedHashMap<String,Exam>();
  for(var exam:examRows)if(Objects.equals(examVersions.get(exam.id()),exam.revision())&&exam.total()>0)first.putIfAbsent(exam.id(),exam);
  var firstInWindow=first.values().stream().filter(e->!e.at().isBefore(from)).toList();
  var assistance=List.of("NO_AI_REPORTED","AI_REPORTED","UNKNOWN").stream().map(type->{
   var selected=firstInWindow.stream().filter(e->type.equals(e.assistance())).toList();
   var timed=selected.stream().filter(e->e.minutes()!=null&&e.minutes()>0&&e.minutes()<=600).toList();
   return new Assistance(type,selected.size(),selected.stream().filter(e->e.passed()==e.total()).count(),timed.size(),
     timed.isEmpty()?null:timed.stream().mapToInt(Exam::minutes).sum(),timed.stream().filter(e->e.passed()==e.total()).count());
  }).toList();
  return new Report(from.toLocalDate().toString(),now.toLocalDate().toString(),retention,mistakes,assistance,
   "인출은 직전 GOOD 자기평가 이후 실제 평가 간격별 최신 자기평가(카드당 1개)를 집계합니다. 외부 복습 여부는 확인할 수 없습니다. 오답 분류는 현재 메모이며 원인 확정이 아닙니다. 백지 시험 첫 저장 결과의 AI 도움과 소요 시간은 선택적 자기 기록입니다. 그룹별 문제 난이도와 표본이 다르므로 인과적 효과나 실제 집중 시간을 의미하지 않습니다.");
 }
 static String band(Duration elapsed){
  if(elapsed.compareTo(Duration.ofDays(1))<0)return null;
  if(elapsed.compareTo(Duration.ofDays(7))<0)return "24H_TO_7D";
  if(elapsed.compareTo(Duration.ofDays(30))<0)return "7D_TO_30D";
  return "30D_PLUS";
 }
 private static class Accumulator{
  final Map<String,Boolean> latest=new HashMap<>();
  Delay view(String band){long good=latest.values().stream().filter(Boolean::booleanValue).count();return new Delay(band,latest.size(),good,latest.isEmpty()?null:100.0*good/latest.size());}
 }
 private record Recall(String id,String rating,String origin,LocalDateTime at){}
 private record Exam(String id,String revision,int passed,int total,String assistance,Integer minutes,LocalDateTime at){}
 public record Delay(String band,int cards,long good,Double goodPercent){}
 public record Mistake(long questionId,String prompt,String currentCause,long incorrect,long attempts){}
 public record Assistance(String kind,int firstAttempts,long passed,int timedAttempts,Integer reportedMinutes,long timedPassed){}
 public record Report(String start,String end,List<Delay> delayedRecall,List<Mistake> mistakes,List<Assistance> assistance,String notice){}
}
