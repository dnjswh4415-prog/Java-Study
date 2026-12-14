package com.example.studycoach.workbench;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.util.*;
import static org.springframework.http.HttpStatus.*;
@RestController
@RequestMapping("/api/workbench/spring-project")
public class SpringProjectController{
 private final SpringProjectRunner runner;private final JdbcTemplate db;private final ObjectMapper mapper;private final Map<String,Challenge> challenges;
 public SpringProjectController(SpringProjectRunner runner,JdbcTemplate db,ObjectMapper mapper)throws IOException{
  this.runner=runner;this.db=db;this.mapper=mapper;var list=new LinkedHashMap<String,Challenge>();
  for(String file:List.of("challenge","coupon-claim","seat-cancellation","bundle-reservation")){
   try(var in=new ClassPathResource("spring-project/"+file+".json").getInputStream()){var c=mapper.readValue(in,Challenge.class);
    if(!c.files().stream().map(File::name).toList().equals(SpringProjectRunner.FILES)||c.publicTests()!=(c.id().equals("bundle-reservation")?0:4)||c.fullTests()!=SpringProjectRunner.CHECKS.get(c.id()).size()||list.put(c.id(),c)!=null)throw new IllegalStateException("invalid Spring challenge");
   }
  }challenges=Collections.unmodifiableMap(list);
 }
 Challenge challenge(String id){var c=challenges.get(id);if(c==null)throw new ResponseStatusException(NOT_FOUND);return c;}
 @GetMapping public Catalog catalog(@RequestParam(defaultValue="reservation-api") String challengeId){var c=challenge(challengeId);return new Catalog(runner.enabled(),c,history(c.id()),challenges.values().stream().map(v->new Option(v.id(),v.title(),v.id().equals("coupon-claim")?"입문":SpringProjectRunner.independent(v.id())?"독립 응용 시험":"중급",v.fullTests())).toList());}
 public List<History> history(){return history(null);}
 @GetMapping("/history") public List<History> history(@RequestParam(required=false) String challengeId){
  String sql="SELECT id,challenge_id,revision,result,passed,total,created_at,engine,training_context FROM spring_project_attempts";
  Object[] parameters={};
  if(challengeId!=null){
   parameters=new Object[]{challenge(challengeId).id()};
   sql+=" WHERE challenge_id=?";
  }
  return db.query(sql+" ORDER BY created_at DESC,id DESC LIMIT 100",
    (r,n)->new History(r.getString(1),r.getString(2),r.getString(3),r.getString(4),r.getInt(5),r.getInt(6),
      r.getTimestamp(7).toLocalDateTime().toString(),r.getString(8),r.getString(9)),parameters);
 }
 @GetMapping("/history/{id}") public Detail detail(@PathVariable String id)throws IOException{
  var rows=db.query("SELECT source_json,revision,challenge_id,engine,result,passed,total,case_json FROM spring_project_attempts WHERE id=?",(r,n)->new Stored(r.getString(1),r.getString(2),r.getString(3),r.getString(4),r.getString(5),r.getInt(6),r.getInt(7),r.getString(8)),id);
  if(rows.isEmpty())throw new ResponseStatusException(NOT_FOUND);var row=rows.getFirst();
  return new Detail(row.revision(),mapper.readValue(row.source(),new TypeReference<Map<String,String>>(){}),row.challengeId(),row.engine(),row.status(),row.passed(),row.total(),row.cases()==null?List.of():mapper.readValue(row.cases(),new TypeReference<List<SpringProjectRunner.CaseResult>>(){}));
 }
 @PostMapping("/run") public Result run(@Valid @RequestBody Submission request)throws IOException{
  String context=request.trainingContext()==null?"STANDALONE":request.trainingContext();
  if(!Set.of("STANDALONE","PROGRESSIVE").contains(context))throw new ResponseStatusException(BAD_REQUEST,"훈련 기록 유형 오류");
  var c=challenge(request.challengeId()==null?"reservation-api":request.challengeId());
  var engine=request.engine()==null?SpringProjectRunner.Engine.H2:request.engine();
  if(!c.revision().equals(request.revision()))throw new ResponseStatusException(CONFLICT,"실습 버전 변경");
  SpringProjectRunner.validate(request.files());
  if(SpringProjectRunner.independent(c.id())&&request.mode()==SpringProjectRunner.Mode.PUBLIC)throw new ResponseStatusException(BAD_REQUEST,"응용 시험은 전체 제출만 허용합니다.");
  var result=runner.run(c.id(),engine,request.mode(),request.files());String id=null;
  if(request.mode()==SpringProjectRunner.Mode.FULL&&Set.of("PASS","FAIL").contains(result.status())){
   id=UUID.randomUUID().toString();
   db.update("INSERT INTO spring_project_attempts(id,challenge_id,revision,source_json,result,passed,total,engine,case_json,training_context) VALUES(?,?,?,?,?,?,?,?,?,?)",id,c.id(),c.revision(),mapper.writeValueAsString(request.files()),result.status(),result.passed(),result.total(),engine.name(),mapper.writeValueAsString(result.cases()),context);
  }
  return new Result(id,result.status(),result.passed(),result.total(),result.feedback(),id!=null,engine.name(),result.cases(),result.location());
 }
 public record File(String name,String code){}
 public record Challenge(String id,String revision,String title,String description,List<String> requirements,List<String> contracts,String why,String aiEra,List<String> hints,List<String> reflection,List<String> sourceUrls,List<File> files,int publicTests,int fullTests){}
 public record Option(String id,String title,String difficulty,int tests){}
 public record Catalog(boolean enabled,Challenge challenge,List<History> history,List<Option> options){}
 public record History(String id,String challengeId,String revision,String status,int passed,int total,String createdAt,String engine,String trainingContext){}
 private record Stored(String source,String revision,String challengeId,String engine,String status,int passed,int total,String cases){}
 public record Detail(String revision,Map<String,String> files,String challengeId,String engine,String status,int passed,int total,List<SpringProjectRunner.CaseResult> cases){}
 public record Submission(@NotBlank @Size(max=80) String revision,@NotNull SpringProjectRunner.Mode mode,@NotNull @Size(min=3,max=3) Map<String,String> files,@Size(max=80) String challengeId,SpringProjectRunner.Engine engine,@Size(max=20) String trainingContext){public Submission(String revision,SpringProjectRunner.Mode mode,Map<String,String> files,String challengeId,SpringProjectRunner.Engine engine){this(revision,mode,files,challengeId,engine,null);}}
 public record Result(String id,String status,int passed,int total,String feedback,boolean saved,String engine,List<SpringProjectRunner.CaseResult> cases,SpringProjectRunner.Location location){}
}
