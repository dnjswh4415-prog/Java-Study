package com.example.studycoach.workbench;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.*;
import static org.springframework.http.HttpStatus.*;

@Service
public class StudyActivityService {
 static final Set<String> KINDS=Set.of("CONCEPT","PRACTICE","REVIEW","OTHER","IDLE");
 private final JdbcTemplate db;private final AdaptivePathService paths;
 public StudyActivityService(JdbcTemplate db,AdaptivePathService paths){this.db=db;this.paths=paths;}
 private void lock(){db.queryForObject("SELECT id FROM study_activity_lock WHERE id=1 FOR UPDATE",Integer.class);}
 @Transactional public Started start(String node){
  if(paths.catalog().targets().stream().noneMatch(t->t.id().equals(node)))throw new ResponseStatusException(NOT_FOUND);
  lock();db.update("DELETE FROM study_activity_sessions");
  String id=UUID.randomUUID().toString();
  db.update("INSERT INTO study_activity_sessions VALUES(?,?,?,'IDLE',FALSE)",id,node,System.currentTimeMillis());
  return new Started(id,node);
 }
 @Transactional public void pulse(String id,String kind,boolean active){
  if(!KINDS.contains(kind))throw new ResponseStatusException(BAD_REQUEST);
  lock();var rows=db.query("SELECT node_id,last_at_ms,last_kind,active FROM study_activity_sessions WHERE id=?",(r,i)->new State(r.getString(1),r.getLong(2),r.getString(3),r.getBoolean(4)),id);
  if(rows.isEmpty())throw new ResponseStatusException(CONFLICT,"측정 세션이 종료되었습니다.");
  var old=rows.getFirst();long now=System.currentTimeMillis();
  long elapsed=credit(old.at(),now,old.kind(),kind,old.active(),active);
  if(elapsed>0){
   var zone=ZoneId.systemDefault();
   var day=Instant.ofEpochMilli(old.at()).atZone(zone).toLocalDate();
   long midnight=day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
   long first=Math.min(elapsed,midnight-old.at());
   add(day,old.node(),kind,first);
   if(elapsed>first)add(day.plusDays(1),old.node(),kind,elapsed-first);
  }
  db.update("UPDATE study_activity_sessions SET last_at_ms=?,last_kind=?,active=? WHERE id=?",now,kind,active&&!kind.equals("IDLE"),id);
 }
 static long credit(long last,long now,String before,String after,boolean wasActive,boolean active){
  long gap=now-last;
  return wasActive&&active&&before.equals(after)&&!after.equals("IDLE")&&gap>0&&gap<=35_000?gap:0;
 }
 private void add(LocalDate day,String node,String kind,long ms){
  if(ms<=0)return;
  int updated=db.update("UPDATE study_activity_daily SET observed_ms=observed_ms+? WHERE study_day=? AND node_id=? AND kind=?",ms,day,node,kind);
  if(updated==0)db.update("INSERT INTO study_activity_daily VALUES(?,?,?,?)",day,node,kind,ms);
 }
 @Transactional public void stop(String id){lock();db.update("DELETE FROM study_activity_sessions WHERE id=?",id);}
 @Transactional(readOnly=true) public List<Observation> observations(){
  return db.query("SELECT node_id,kind,SUM(observed_ms),COUNT(*) FROM study_activity_daily WHERE study_day>=? AND study_day<=? GROUP BY node_id,kind ORDER BY node_id,kind",(r,i)->new Observation(r.getString(1),r.getString(2),r.getLong(3)/1000,r.getInt(4)),LocalDate.now().minusDays(27),LocalDate.now());
 }
 // Bounded adjustment based on observed allocation AND current weakness; no causal learning claims.
 static int conceptMinutes(int remaining,String status,boolean recurring,List<Observation> records){
  int baseline=recurring?Math.max(5,remaining/4):status.equals("REVISIT")?Math.max(5,remaining/3):remaining/2;
  if(!status.equals("REVISIT"))return baseline;
  long concept=records.stream().filter(r->r.kind().equals("CONCEPT")).mapToLong(Observation::seconds).sum();
  long practice=records.stream().filter(r->r.kind().equals("PRACTICE")).mapToLong(Observation::seconds).sum();
  int days=records.stream().filter(r->r.kind().equals("CONCEPT")||r.kind().equals("PRACTICE")).mapToInt(Observation::days).max().orElse(0);
  if(days<3||concept+practice<1800)return baseline;
  if(practice*100<40*(concept+practice))return Math.max(5,remaining/4);
  if(concept*100<20*(concept+practice))return Math.max(5,remaining/3);
  return baseline;
 }
 private record State(String node,long at,String kind,boolean active){}
 public record Started(String id,String nodeId){}
 public record Observation(String nodeId,String kind,long seconds,int days){}
}
