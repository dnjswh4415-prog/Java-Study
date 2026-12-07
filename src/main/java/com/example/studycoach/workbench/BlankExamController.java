package com.example.studycoach.workbench;
import com.example.studycoach.grader.DockerSandbox;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.Semaphore;
import static org.springframework.http.HttpStatus.*;
@RestController
@RequestMapping("/api/workbench/blank-exam")
public class BlankExamController {
 private final DockerSandbox sandbox;
 private final JdbcTemplate jdbc;
 private final List<Task> tasks;
 private final Semaphore slot=new Semaphore(1);
 public BlankExamController(DockerSandbox sandbox,JdbcTemplate jdbc,ObjectMapper mapper)throws IOException{
  this.sandbox=sandbox;this.jdbc=jdbc;
  try(var in=new ClassPathResource("blank-exam/tasks.json").getInputStream()){tasks=List.copyOf(mapper.readValue(in,new TypeReference<List<Task>>(){}));}
  for(var t:tasks)if(t.cases().size()!=t.total()||t.total()<2)throw new IllegalStateException("invalid exam cases");
 }
 @GetMapping public Catalog catalog(){return new Catalog(sandbox.enabled(),tasks.stream().map(t->new PublicTask(t.id(),t.title(),t.nodeId(),t.description(),t.sampleInput(),t.sampleOutput(),t.total())).toList());}
 @GetMapping("/history") public List<History> history(){return jdbc.query("SELECT id,task_id,revision,passed,total,created_at,assistance,reported_minutes FROM blank_exam_attempts ORDER BY created_at DESC,id DESC LIMIT 30",(rs,n)->new History(rs.getString(1),rs.getString(2),rs.getString(3),rs.getInt(4),rs.getInt(5),rs.getTimestamp(6).toLocalDateTime().toString(),rs.getString(7),rs.getObject(8,Integer.class)));}
 @PostMapping("/{id}/submit") public Result submit(@PathVariable String id,@Valid @RequestBody Submission r){
  var t=tasks.stream().filter(x->x.id().equals(id)).findFirst().orElseThrow(()->new ResponseStatusException(NOT_FOUND));
  String assistance=r.assistance()==null?"UNKNOWN":r.assistance();
  if(!Set.of("UNKNOWN","NO_AI_REPORTED","AI_REPORTED").contains(assistance)||r.reportedMinutes()!=null&&(r.reportedMinutes()<1||r.reportedMinutes()>600))throw new ResponseStatusException(BAD_REQUEST);
  if(r.code().getBytes(StandardCharsets.UTF_8).length>5000)throw new ResponseStatusException(BAD_REQUEST);
  if(!sandbox.enabled())throw new ResponseStatusException(SERVICE_UNAVAILABLE);
  if(!slot.tryAcquire())throw new ResponseStatusException(TOO_MANY_REQUESTS);
  try{
   int passed=0;String feedback="모든 입력 검증 통과. 구현 방식과 숙련도까지 보장하지 않습니다.";
   for(var c:t.cases()){
    var run=sandbox.run(DockerSandbox.Kind.JAVA,r.code(),"",c.get(0));
    if(run.exitCode()!=0){feedback="컴파일 또는 실행 미통과. 오류·시간·출력 제한을 확인하세요.";break;}
    if(!run.output().replace("\r\n","\n").strip().equals(c.get(1).strip())){feedback="결과 불일치. 빈 입력, 범위, 실패 조건을 검토하세요.";break;}
    passed++;
   }
   String attempt=UUID.randomUUID().toString();
   jdbc.update("INSERT INTO blank_exam_attempts(id,task_id,revision,source_code,passed,total,feedback,assistance,reported_minutes) VALUES(?,?,?,?,?,?,?,?,?)",attempt,id,t.revision(),r.code(),passed,t.total(),feedback,assistance,r.reportedMinutes());
   return new Result(attempt,passed,t.total(),feedback);
  }finally{slot.release();}
 }
 public record Task(String id,String title,String nodeId,String description,String sampleInput,String sampleOutput,List<List<String>> cases,String solution,String revision,int total){}
 public record PublicTask(String id,String title,String nodeId,String description,String sampleInput,String sampleOutput,int total){}
 public record Catalog(boolean enabled,List<PublicTask> tasks){}
 public record Submission(@NotBlank @Size(max=5000) String code,String assistance,@Min(1) @Max(600) Integer reportedMinutes){public Submission(String code){this(code,null,null);}}
 public record Result(String id,int passed,int total,String feedback){}
 public record History(String id,String taskId,String revision,int passed,int total,String createdAt,String assistance,Integer reportedMinutes){}
}
