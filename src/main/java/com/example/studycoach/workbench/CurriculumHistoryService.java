package com.example.studycoach.workbench;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDate;
import java.util.*;
import static org.springframework.http.HttpStatus.*;

/** Local single-user versioned plans. Marks are self reports, not assessment or mastery. */
@Service
public class CurriculumHistoryService {
 private final JdbcTemplate db;
 private final ObjectMapper mapper;
 private final LongTermCurriculumService planner;
 public CurriculumHistoryService(JdbcTemplate db,ObjectMapper mapper,LongTermCurriculumService planner){
  this.db=db;this.mapper=mapper;this.planner=planner;
 }
 @Transactional(readOnly=true)
 public List<Summary> history(){
  return db.query("SELECT id,goal_id,version,target_id,created_at FROM curriculum_plan_history ORDER BY created_at DESC,goal_id,version DESC LIMIT 30",
    (rs,i)->new Summary(rs.getString(1),rs.getString(2),rs.getInt(3),rs.getString(4),rs.getTimestamp(5).toLocalDateTime().toString()));
 }
 @Transactional(readOnly=true)
 public Saved get(String id){return view(load(id));}
 @Transactional
 public Saved create(String target,int days,int minutes,boolean skipObserved){
  lock();
  return insert(UUID.randomUUID().toString(),1,skipObserved,planner.preview(target,days,minutes,skipObserved));
 }
 @Transactional
 public Saved replan(String id,int days,int minutes,boolean skipObserved){
  lock();var old=load(id);requireLatest(old);
  var markedNodes=new HashSet<String>();
  for(var row:db.query("SELECT id,goal_id,version,skip_observed,snapshot FROM curriculum_plan_history WHERE goal_id=? ORDER BY version",
     (r,i)->new Row(r.getString(1),r.getString(2),r.getInt(3),r.getBoolean(4),decode(r.getString(5))),old.goalId())){
   var marked=marks(row.id());
   row.plan().calendar().stream().filter(d->marked.contains(d.date())&&d.nodeId()!=null).forEach(d->markedNodes.add(d.nodeId()));
  }
  // Unmarked, unobserved or currently weak units remain eligible, including missed days.
  var next=planner.preview(old.plan().targetId(),days,minutes,skipObserved,markedNodes);
  return insert(old.goalId(),old.version()+1,skipObserved,next);
 }
 @Transactional
 public Saved mark(String id,String day,boolean done){
  lock();var row=load(id);requireLatest(row);
  LocalDate date;
  try{date=LocalDate.parse(day);}catch(RuntimeException e){throw new ResponseStatusException(BAD_REQUEST,"날짜 형식 오류");}
  if(date.isAfter(LocalDate.now())||row.plan().calendar().stream().noneMatch(d->d.date().equals(day)))
   throw new ResponseStatusException(BAD_REQUEST,"계획에 포함된 오늘 또는 지난 날짜만 기록할 수 있습니다.");
  if(done)db.update("MERGE INTO curriculum_day_marks(plan_id,study_day) KEY(plan_id,study_day) VALUES(?,?)",id,date);
  else db.update("DELETE FROM curriculum_day_marks WHERE plan_id=? AND study_day=?",id,date);
  return view(row);
 }
 private void lock(){db.queryForObject("SELECT id FROM curriculum_history_lock WHERE id=1 FOR UPDATE",Integer.class);}
 private boolean latest(Row r){return db.queryForObject("SELECT MAX(version) FROM curriculum_plan_history WHERE goal_id=?",Integer.class,r.goalId())==r.version();}
 private void requireLatest(Row r){if(!latest(r))throw new ResponseStatusException(CONFLICT,"이전 계획은 읽기 전용입니다. 최신 계획을 선택하세요.");}
 private Saved insert(String goal,int version,boolean skip,LongTermCurriculumService.Roadmap plan){
  var row=new Row(UUID.randomUUID().toString(),goal,version,skip,plan);
  db.update("INSERT INTO curriculum_plan_history(id,goal_id,version,target_id,skip_observed,snapshot) VALUES(?,?,?,?,?,?)",row.id(),goal,version,plan.targetId(),skip,encode(plan));
  return view(row);
 }
 private Row load(String id){
  return db.query("SELECT id,goal_id,version,skip_observed,snapshot FROM curriculum_plan_history WHERE id=?",
   (r,i)->new Row(r.getString(1),r.getString(2),r.getInt(3),r.getBoolean(4),decode(r.getString(5))),id)
   .stream().findFirst().orElseThrow(()->new ResponseStatusException(NOT_FOUND,"계획 없음"));
 }
 private Set<String> marks(String id){
  return new TreeSet<>(db.query("SELECT study_day FROM curriculum_day_marks WHERE plan_id=? ORDER BY study_day",(r,i)->r.getDate(1).toLocalDate().toString(),id));
 }
 private Saved view(Row row){
  var marked=marks(row.id());String today=LocalDate.now().toString();
  var successors=db.query("SELECT created_at FROM curriculum_plan_history WHERE goal_id=? AND version=?",(r,i)->r.getTimestamp(1).toLocalDateTime().toLocalDate().toString(),row.goalId(),row.version()+1);
  String cutoff=successors.isEmpty()||successors.getFirst().compareTo(today)>0?today:successors.getFirst();
  long elapsed=row.plan().calendar().stream().filter(d->d.date().compareTo(cutoff)<0).count();
  long missed=row.plan().calendar().stream().filter(d->d.date().compareTo(cutoff)<0&&!marked.contains(d.date())).count();
  return new Saved(row.id(),row.goalId(),row.version(),latest(row),row.skipObserved(),row.plan(),List.copyOf(marked),elapsed,missed,
   "활동 완료 표시는 자기 기록입니다. 이전 버전은 교체일 전까지만 지난 날짜를 집계합니다. 미표시 날짜는 미확인으로 집계하며 실제 학습하지 않았다는 증거가 아닙니다. 재계획 시 이전 활동 표시와 현재 평가 관찰을 함께 사용합니다.");
 }
 private String encode(LongTermCurriculumService.Roadmap p){try{return mapper.writeValueAsString(p);}catch(Exception e){throw new IllegalStateException("plan serialization failed",e);}}
 private LongTermCurriculumService.Roadmap decode(String value){try{return mapper.readValue(value,LongTermCurriculumService.Roadmap.class);}catch(Exception e){throw new IllegalStateException("plan snapshot invalid",e);}}
 private record Row(String id,String goalId,int version,boolean skipObserved,LongTermCurriculumService.Roadmap plan){}
 public record Summary(String id,String goalId,int version,String targetId,String createdAt){}
 public record Saved(String id,String goalId,int version,boolean latest,boolean skipObserved,LongTermCurriculumService.Roadmap plan,List<String> markedDays,long elapsedDays,long unmarkedPastDays,String notice){}
}
