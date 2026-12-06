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
 private final SpringProjectRunner runner;private final JdbcTemplate db;private final ObjectMapper mapper;private final Challenge challenge;
 public SpringProjectController(SpringProjectRunner runner,JdbcTemplate db,ObjectMapper mapper)throws IOException{
  this.runner=runner;this.db=db;this.mapper=mapper;
  try(var in=new ClassPathResource("spring-project/challenge.json").getInputStream()){challenge=mapper.readValue(in,Challenge.class);}
  if(!challenge.files().stream().map(File::name).toList().equals(SpringProjectRunner.FILES)||challenge.publicTests()!=4||challenge.fullTests()!=10)throw new IllegalStateException("invalid Spring challenge");
 }
 @GetMapping public Catalog catalog(){return new Catalog(runner.enabled(),challenge,history());}
 @GetMapping("/history") public List<History> history(){
  return db.query("SELECT id,challenge_id,revision,result,passed,total,created_at FROM spring_project_attempts ORDER BY created_at DESC,id DESC LIMIT 30",(r,n)->new History(r.getString(1),r.getString(2),r.getString(3),r.getString(4),r.getInt(5),r.getInt(6),r.getTimestamp(7).toLocalDateTime().toString()));
 }
 @GetMapping("/history/{id}") public Detail detail(@PathVariable String id)throws IOException{
  var rows=db.query("SELECT source_json,revision FROM spring_project_attempts WHERE id=?",(r,n)->Map.of("json",r.getString(1),"revision",r.getString(2)),id);
  if(rows.isEmpty())throw new ResponseStatusException(NOT_FOUND);var row=rows.getFirst();
  return new Detail(row.get("revision"),mapper.readValue(row.get("json"),new TypeReference<Map<String,String>>(){}));
 }
 @PostMapping("/run") public Result run(@Valid @RequestBody Submission request)throws IOException{
  if(!challenge.revision().equals(request.revision()))throw new ResponseStatusException(CONFLICT,"실습 버전 변경");
  SpringProjectRunner.validate(request.files());
  var result=runner.run(request.mode(),request.files());String id=null;
  if(request.mode()==SpringProjectRunner.Mode.FULL&&Set.of("PASS","FAIL").contains(result.status())){
   id=UUID.randomUUID().toString();
   db.update("INSERT INTO spring_project_attempts(id,challenge_id,revision,source_json,result,passed,total) VALUES(?,?,?,?,?,?,?)",id,challenge.id(),challenge.revision(),mapper.writeValueAsString(request.files()),result.status(),result.passed(),result.total());
  }
  return new Result(id,result.status(),result.passed(),result.total(),result.feedback(),id!=null);
 }
 public record File(String name,String code){}
 public record Challenge(String id,String revision,String title,String description,List<String> requirements,List<String> contracts,String why,String aiEra,List<String> hints,List<String> reflection,List<String> sourceUrls,List<File> files,int publicTests,int fullTests){}
 public record Catalog(boolean enabled,Challenge challenge,List<History> history){}
 public record History(String id,String challengeId,String revision,String status,int passed,int total,String createdAt){}
 public record Detail(String revision,Map<String,String> files){}
 public record Submission(@NotBlank @Size(max=80) String revision,@NotNull SpringProjectRunner.Mode mode,@NotNull @Size(min=3,max=3) Map<String,String> files){}
 public record Result(String id,String status,int passed,int total,String feedback,boolean saved){}
}
