package com.example.studycoach.ai;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDate;
import java.util.*;
import static org.springframework.http.HttpStatus.*;
/** All production model gateways reserve one attempt before network IO. No prompts or credentials stored. */
@Service
public class GlobalAiBudget {
 private final JdbcTemplate db;private final Map<String,Integer> limits;
 public GlobalAiBudget(JdbcTemplate db,@Value("${coach.ai.global-local-limit:60}") int local,@Value("${coach.ai.global-cloud-limit:12}") int cloud,@Value("${coach.ai.global-embedding-limit:60}") int embedding){
  this.db=db;if(local<0||cloud<0||embedding<0||local>1000||cloud>1000||embedding>1000)throw new IllegalArgumentException("AI daily limits: 0..1000");limits=Map.of("LOCAL",local,"CLOUD",cloud,"EMBEDDING",embedding);
 }
 @Transactional(propagation=Propagation.REQUIRES_NEW) public String reserve(String provider,String pool){
  int limit=limits.getOrDefault(pool,-1);if(limit<0)throw new IllegalArgumentException("unknown pool");
  db.queryForObject("SELECT id FROM global_ai_lock WHERE id=1 FOR UPDATE",Integer.class);
  var day=LocalDate.now();int used=db.queryForObject("SELECT COUNT(*) FROM global_ai_calls WHERE call_day=? AND pool=?",Integer.class,day,pool);
  if(used>=limit)throw new ResponseStatusException(TOO_MANY_REQUESTS,"통합 AI 일일 호출 예산이 부족합니다.");
  String id=UUID.randomUUID().toString();db.update("INSERT INTO global_ai_calls(id,provider,pool,call_day,outcome) VALUES(?,?,?,?,'ATTEMPT')",id,provider,pool,day);return id;
 }
 @Transactional(propagation=Propagation.REQUIRES_NEW) public void finish(String id,ModelReply reply){
  if(id==null)return;db.update("UPDATE global_ai_calls SET outcome=?,input_tokens=?,output_tokens=? WHERE id=? AND outcome='ATTEMPT'",reply==null?"FAILED":"RECEIVED",reply==null?null:reply.inputTokens(),reply==null?null:reply.outputTokens(),id);
 }
 @Transactional(readOnly=true) public List<Pool> status(){
  var day=LocalDate.now();var result=new ArrayList<Pool>();
  for(String p:List.of("LOCAL","CLOUD","EMBEDDING")){
   var rows=db.query("SELECT COUNT(*),COALESCE(SUM(input_tokens),0),COALESCE(SUM(output_tokens),0),COUNT(input_tokens),COUNT(output_tokens) FROM global_ai_calls WHERE call_day=? AND pool=?",(r,n)->new Pool(p,limits.get(p),r.getInt(1),Math.max(0,limits.get(p)-r.getInt(1)),r.getLong(2),r.getLong(3),r.getInt(4),r.getInt(5)),day,p);result.add(rows.getFirst());
  }return result;
 }
 public record Pool(String pool,int limit,int used,int remaining,long reportedInputTokens,long reportedOutputTokens,int inputMeasuredCalls,int outputMeasuredCalls){}
}
