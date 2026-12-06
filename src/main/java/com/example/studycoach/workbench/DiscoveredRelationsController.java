package com.example.studycoach.workbench;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@RestController
@RequestMapping("/api/workbench/discovered-relations")
public class DiscoveredRelationsController {
 private final JdbcTemplate jdbc;
 private final RetentionService retention;
 public DiscoveredRelationsController(JdbcTemplate jdbc,RetentionService retention){this.jdbc=jdbc;this.retention=retention;}
 @GetMapping public List<Candidate> candidates(){
  var cards=new HashMap<String,RetentionService.Card>();for(var c:retention.cards())cards.put(c.id(),c);
  var sessions=new LinkedHashMap<String,Set<String>>();
  var days=new HashMap<String,String>();
  jdbc.query("SELECT i.session_id,i.card_id,i.revision,s.created_at FROM retention_items i JOIN retention_sessions s ON s.id=i.session_id WHERE s.status='DONE' AND i.rating IN ('AGAIN','HARD') ORDER BY s.created_at DESC LIMIT 2000",rs->{
   var c=cards.get(rs.getString("card_id"));if(c==null||!c.revision().equals(rs.getString("revision")))return;
   String id=rs.getString("session_id");sessions.computeIfAbsent(id,x->new TreeSet<>()).add(c.nodeId());days.put(id,rs.getTimestamp("created_at").toLocalDateTime().toLocalDate().toString());
  });
  var pairs=new HashMap<Pair,Set<String>>();
  for(var e:sessions.entrySet()){var ids=new ArrayList<>(e.getValue());for(int i=0;i<ids.size();i++)for(int j=i+1;j<ids.size();j++)pairs.computeIfAbsent(new Pair(ids.get(i),ids.get(j)),x->new HashSet<>()).add(days.get(e.getKey()));}
  return pairs.entrySet().stream().filter(e->e.getValue().size()>=2).map(e->new Candidate(e.getKey().a(),e.getKey().b(),e.getValue().size(),"서로 다른 날짜의 완료 시험에서 함께 어려웠던 개념. 인과나 선수 방향은 미확인.")).sorted(Comparator.comparingInt(Candidate::distinctDays).reversed().thenComparing(Candidate::a).thenComparing(Candidate::b)).limit(20).toList();
 }
 private record Pair(String a,String b){}
 public record Candidate(String a,String b,int distinctDays,String reason){}
}
