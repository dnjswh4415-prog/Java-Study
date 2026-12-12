package com.example.studycoach.workbench;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.*;
import java.util.*;
import java.io.IOException;
import static org.springframework.http.HttpStatus.*;
@RestController @RequestMapping("/api/workbench/commerce-evolution")
public class CommerceEvolutionController {
 private final CommerceEvolutionRunner runner;
 private final JdbcTemplate db;
 private final ObjectMapper mapper;
 private final Map<String,String> starter;
 public CommerceEvolutionController(CommerceEvolutionRunner runner,JdbcTemplate db,ObjectMapper mapper)throws IOException{
  this.runner=runner;this.db=db;this.mapper=mapper;
  try(var in=new ClassPathResource("commerce-evolution/starter.json").getInputStream()){starter=Map.copyOf(mapper.readValue(in,new TypeReference<Map<String,String>>(){}));}
  CommerceEvolutionRunner.validate(starter);
 }
 @GetMapping public ResponseEntity<Catalog> catalog(){return reply(new Catalog(runner.enabled(),CommerceEvolutionRunner.REVISION,starter,history(),CommerceEvolutionRunner.V4_REVISION,CommerceEvolutionRunner.V5_REVISION));}
 @GetMapping("/history") public List<History> history(){
  return db.query("SELECT id,stage,revision,engine,result,passed,total,source_hash,baseline_id,created_at FROM commerce_evolution_v5_all_attempts ORDER BY created_at DESC,id DESC LIMIT 100", (r,i)->new History(r.getString(1),r.getInt(2),r.getString(3),r.getString(4),r.getString(5),r.getInt(6),r.getInt(7),r.getString(8),r.getString(9),r.getTimestamp(10).toLocalDateTime().toString()));
 }
 @GetMapping("/history/{id}") public ResponseEntity<Detail> detail(@PathVariable String id)throws IOException{
  var rows=db.query("SELECT source_json,case_json FROM commerce_evolution_v5_all_attempts WHERE id=?",(r,i)->new String[]{r.getString(1),r.getString(2)},id);
  if(rows.isEmpty())throw new ResponseStatusException(NOT_FOUND);
  return reply(new Detail(mapper.readValue(rows.getFirst()[0],new TypeReference<Map<String,String>>(){}),mapper.readValue(rows.getFirst()[1],new TypeReference<List<CommerceEvolutionRunner.CaseResult>>(){})));
 }
 @PostMapping("/run") public ResponseEntity<Result> run(@RequestBody Submission request)throws IOException{
  int stage=request.stage();int expected=CommerceEvolutionRunner.total(stage);
  String revision=CommerceEvolutionRunner.revision(stage);
  if(!revision.equals(request.revision()))throw new ResponseStatusException(CONFLICT,"Revision changed");
  if(request.engine()==null||!Set.of("H2","MYSQL").contains(request.engine()))throw new ResponseStatusException(BAD_REQUEST);
  var files=request.files();String hash=CommerceEvolutionRunner.hash(files);
  String baseline=request.baselineId();
  if(stage==1&&baseline!=null)throw new ResponseStatusException(BAD_REQUEST);
  if(stage>1){
   if(baseline==null||baseline.length()>36)throw new ResponseStatusException(CONFLICT,"Previous stage required");
   var hashes=db.queryForList("SELECT source_hash FROM commerce_evolution_v5_all_attempts WHERE id=? AND stage=? AND revision=? AND engine='MYSQL' AND result='PASS' AND passed=total AND total=?",String.class,baseline,stage-1,CommerceEvolutionRunner.revision(stage-1),CommerceEvolutionRunner.total(stage-1));
   if(hashes.size()!=1||hash.equals(hashes.getFirst()))throw new ResponseStatusException(CONFLICT,"Previous passing code and changed source required");
  }
  if(request.engine().equals("MYSQL")){
   Integer n=db.queryForObject("SELECT COUNT(*) FROM commerce_evolution_v5_all_attempts WHERE stage=? AND revision=? AND engine='H2' AND result='PASS' AND passed=total AND total=? AND source_hash=? AND (baseline_id=? OR (baseline_id IS NULL AND ? IS NULL))",Integer.class,stage,revision,expected,hash,baseline,baseline);
   if(n==null||n==0)throw new ResponseStatusException(CONFLICT,"Pass H2 with identical source first");
  }
  var result=runner.run(stage,request.engine(),files);String id=null;
  if(Set.of("PASS","FAIL").contains(result.status())){
   id=UUID.randomUUID().toString();
   String table=stage==5?"commerce_evolution_v5_attempts":stage==4?"commerce_evolution_v4_attempts":"commerce_evolution_attempts";
   db.update("INSERT INTO "+table+"(id,stage,revision,engine,result,passed,total,source_hash,baseline_id,source_json,case_json) VALUES(?,?,?,?,?,?,?,?,?,?,?)",id,stage,revision,request.engine(),result.status(),result.passed(),result.total(),hash,baseline,mapper.writeValueAsString(files),mapper.writeValueAsString(result.cases()));
  }
  return reply(new Result(id,hash,result));
 }
 private static <T> ResponseEntity<T> reply(T value){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(value);}
 public record Catalog(boolean enabled,String revision,Map<String,String> starter,List<History> history,String stage4Revision,String stage5Revision){}
 public record History(String id,int stage,String revision,String engine,String status,int passed,int total,String sourceHash,String baselineId,String createdAt){}
 public record Detail(Map<String,String> files,List<CommerceEvolutionRunner.CaseResult> cases){}
 public record Submission(int stage,String revision,String engine,String baselineId,Map<String,String> files){}
 public record Result(String id,String sourceHash,CommerceEvolutionRunner.Run result){}
}
