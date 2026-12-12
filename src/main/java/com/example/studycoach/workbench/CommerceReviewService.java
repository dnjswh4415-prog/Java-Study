package com.example.studycoach.workbench;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import java.util.*;
import java.time.LocalDateTime;

/** Bounded review suggestions, not a skill score; use only stored actual case outcomes. */
@Service
public class CommerceReviewService {
 private final JdbcTemplate db;private final ObjectMapper mapper;
 public CommerceReviewService(JdbcTemplate db,ObjectMapper mapper){this.db=db;this.mapper=mapper;}
 public List<Review> recommendations(){
  var observations=new ArrayList<Observation>();
  for(String engine:List.of("H2","MYSQL")){
   db.query("SELECT stage,revision,source_hash,case_json,created_at FROM commerce_evolution_v5_all_attempts WHERE engine=? AND result IN ('PASS','FAIL') AND ((stage BETWEEN 1 AND 3 AND revision=?) OR (stage=4 AND revision=?) OR (stage=5 AND revision=?)) ORDER BY created_at DESC,id DESC LIMIT 100",rs->{
    int stage=rs.getInt(1);
    try{
     var cases=mapper.readTree(rs.getString(4));
     if(!cases.isArray()||cases.size()!=CommerceEvolutionRunner.total(stage))return;
     var ids=new HashSet<String>();
     var parsed=new ArrayList<Observation>();
     for(var c:cases){
      String id=c.path("id").asText(),status=c.path("status").asText();
      if(!CommerceEvolutionRunner.cases(stage).contains(id)||!ids.add(id)||!Set.of("PASS","FAIL","ERROR").contains(status))return;
      parsed.add(new Observation(engine,id,status,rs.getString(3),rs.getTimestamp(5).toLocalDateTime()));
     }
     observations.addAll(parsed);
    }catch(com.fasterxml.jackson.core.JsonProcessingException ignored){}
   },engine,CommerceEvolutionRunner.REVISION,CommerceEvolutionRunner.V4_REVISION,CommerceEvolutionRunner.V5_REVISION);
  }
  return summarize(observations);
 }
 static List<Review> summarize(List<Observation> newestFirst){
  record Key(String engine,String id){}
  var closed=new HashSet<Key>();var hashes=new LinkedHashMap<Key,Set<String>>();var latest=new HashMap<Key,LocalDateTime>();
  for(var row:newestFirst){
   var key=new Key(row.engine(),row.id());
   if(closed.contains(key))continue;
   if("PASS".equals(row.status())){closed.add(key);continue;}
   if(!"FAIL".equals(row.status()))continue;
   hashes.computeIfAbsent(key,k->new HashSet<>()).add(row.hash());latest.putIfAbsent(key,row.at());
  }
  return hashes.entrySet().stream().filter(e->e.getValue().size()>=2)
   .map(e->new Review(e.getKey().engine(),e.getKey().id(),e.getValue().size(),latest.get(e.getKey()).toString()))
   .sorted(Comparator.comparingInt(Review::distinctFailedSources).reversed().thenComparing(Review::lastFailure,Comparator.reverseOrder()).thenComparing(Review::engine).thenComparing(Review::caseId)).limit(12).toList();
 }
 record Observation(String engine,String id,String status,String hash,LocalDateTime at){}
 public record Review(String engine,String caseId,int distinctFailedSources,String lastFailure){}
}
