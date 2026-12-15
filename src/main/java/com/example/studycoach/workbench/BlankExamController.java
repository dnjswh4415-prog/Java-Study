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
 private final List<Delayed> delayed;
 private final Semaphore slot=new Semaphore(1);
 public BlankExamController(DockerSandbox sandbox,JdbcTemplate jdbc,ObjectMapper mapper)throws IOException{
  this.sandbox=sandbox;this.jdbc=jdbc;
  try(var in=new ClassPathResource("blank-exam/tasks.json").getInputStream()){tasks=List.copyOf(mapper.readValue(in,new TypeReference<List<Task>>(){}));}
  try(var in=new ClassPathResource("blank-exam/delayed-tasks.json").getInputStream()){delayed=List.copyOf(mapper.readValue(in,new TypeReference<List<Delayed>>(){}));}
  var ids=new HashSet<String>();for(var t:tasks)ids.add(t.id());
  for(var d:delayed)if(!ids.add(d.task().id())||!Set.of(7,30).contains(d.delay())||tasks.stream().noneMatch(t->t.id().equals(d.baseline())&&t.nodeId().equals(d.task().nodeId()))||d.task().cases().size()!=d.task().total())throw new IllegalStateException("invalid delayed exam");
  for(var t:tasks)if(t.cases().size()!=t.total()||t.total()<2)throw new IllegalStateException("invalid exam cases");
 }
 @GetMapping public Catalog catalog(){return new Catalog(sandbox.enabled(),tasks.stream().map(t->new PublicTask(t.id(),t.title(),t.nodeId(),t.description(),t.sampleInput(),t.sampleOutput(),t.total())).toList());}
 @GetMapping("/history") public List<History> history(){return jdbc.query("SELECT id,task_id,revision,passed,total,created_at,assistance,reported_minutes FROM blank_exam_attempts ORDER BY created_at DESC,id DESC LIMIT 30",(rs,n)->new History(rs.getString(1),rs.getString(2),rs.getString(3),rs.getInt(4),rs.getInt(5),rs.getTimestamp(6).toLocalDateTime().toString(),rs.getString(7),rs.getObject(8,Integer.class)));}
 @PostMapping("/{id}/submit") public Result submit(@PathVariable String id,@Valid @RequestBody Submission r){
  var t=tasks.stream().filter(x->x.id().equals(id)).findFirst().orElseThrow(()->new ResponseStatusException(NOT_FOUND));
  return grade(t,r,null);
 }
 @GetMapping("/followups") public List<Followup> followups(){
  var now=java.time.LocalDateTime.now();
  return delayed.stream().map(d->followup(d,now)).toList();
 }
 private History first(Task task){
  return jdbc.query("SELECT id,task_id,revision,passed,total,created_at,assistance,reported_minutes FROM blank_exam_attempts WHERE task_id=? AND revision=? ORDER BY created_at,id LIMIT 1",(rs,n)->new History(rs.getString(1),rs.getString(2),rs.getString(3),rs.getInt(4),rs.getInt(5),rs.getTimestamp(6).toLocalDateTime().toString(),rs.getString(7),rs.getObject(8,Integer.class)),task.id(),task.revision()).stream().findFirst().orElse(null);
 }
 private Followup followup(Delayed d,java.time.LocalDateTime now){
  var base=tasks.stream().filter(t->t.id().equals(d.baseline())).findFirst().orElseThrow();
  var baseline=first(base);var attempt=first(d.task());
  var due=baseline==null?null:java.time.LocalDateTime.parse(baseline.createdAt()).plusDays(d.delay());
  String state=baseline==null?"BASELINE_REQUIRED":attempt!=null?"SUBMITTED":now.isBefore(due)?"WAITING":"AVAILABLE";
  Task t=d.task();
  var question=state.equals("AVAILABLE")?new PublicTask(t.id(),t.title(),t.nodeId(),t.description(),t.sampleInput(),t.sampleOutput(),t.total()):null;
  return new Followup(t.id(),d.baseline(),d.delay(),due==null?null:due.toString(),state,baseline,attempt,question);
 }
 @PostMapping("/{id}/followup-submit") public Result submitFollowup(@PathVariable String id,@Valid @RequestBody Submission r){
  var d=delayed.stream().filter(x->x.task().id().equals(id)).findFirst().orElseThrow(()->new ResponseStatusException(NOT_FOUND));
  return grade(d.task(),r,d);
 }
 public record Probe(@NotBlank @Size(max=5000) String code,
                     @NotNull @Size(max=3000) String input,
                     @NotNull @Size(max=3000) String expected){}
 public record Comparison(boolean completed,String output,Integer firstDifference){}

 @PostMapping("/{id}/practice")
 public Comparison practice(@PathVariable String id,@Valid @RequestBody Probe request){
  // Restrict rehearsal to baseline tasks. Never read a solution or start the follow-up clock.
  if(tasks.stream().noneMatch(t->t.id().equals(id)))throw new ResponseStatusException(NOT_FOUND);
  if(request.code().getBytes(StandardCharsets.UTF_8).length>5000
    ||request.input().getBytes(StandardCharsets.UTF_8).length>3000
    ||request.expected().getBytes(StandardCharsets.UTF_8).length>3000
    ||request.input().indexOf(0)>=0)throw new ResponseStatusException(BAD_REQUEST);
  if(!sandbox.enabled())throw new ResponseStatusException(SERVICE_UNAVAILABLE);
  if(!slot.tryAcquire())throw new ResponseStatusException(TOO_MANY_REQUESTS);
  try{
   var run=sandbox.run(DockerSandbox.Kind.JAVA,request.code(),"",request.input());
   if(run.exitCode()!=0)return new Comparison(false,run.output(),null);
   String[] actual=normalize(run.output()).split("\n"),expected=normalize(request.expected()).split("\n");
   for(int i=0;i<Math.max(actual.length,expected.length);i++){
    if(i>=actual.length||i>=expected.length||!actual[i].equals(expected[i]))
     return new Comparison(true,run.output(),i+1);
   }
   return new Comparison(true,run.output(),null);
  }finally{slot.release();}
 }
 private static String normalize(String text){return text.replace("\r\n","\n").strip();}

 private Result grade(Task t,Submission r,Delayed d){
  String assistance=r.assistance()==null?"UNKNOWN":r.assistance();
  if(!Set.of("UNKNOWN","NO_AI_REPORTED","AI_REPORTED").contains(assistance)||r.reportedMinutes()!=null&&(r.reportedMinutes()<1||r.reportedMinutes()>600))throw new ResponseStatusException(BAD_REQUEST);
  if(r.code().getBytes(StandardCharsets.UTF_8).length>5000)throw new ResponseStatusException(BAD_REQUEST);
  if(!sandbox.enabled())throw new ResponseStatusException(SERVICE_UNAVAILABLE);
  if(!slot.tryAcquire())throw new ResponseStatusException(TOO_MANY_REQUESTS);
  try{
   if(d!=null&&!followup(d,java.time.LocalDateTime.now()).state().equals("AVAILABLE"))throw new ResponseStatusException(CONFLICT,"기한 전이거나 이미 제출한 후속 시험입니다.");
   int passed=0;String feedback="모든 입력 검증 통과. 구현 방식과 숙련도까지 보장하지 않습니다.";
   for(var c:t.cases()){
    var run=sandbox.run(DockerSandbox.Kind.JAVA,r.code(),"",c.get(0));
    if(run.exitCode()!=0){feedback="컴파일 또는 실행 미통과. 오류·시간·출력 제한을 확인하세요.";break;}
    if(!normalize(run.output()).equals(normalize(c.get(1)))){feedback="결과 불일치. 빈 입력, 범위, 실패 조건을 검토하세요.";break;}
    passed++;
   }
   String attempt=UUID.randomUUID().toString();
   jdbc.update("INSERT INTO blank_exam_attempts(id,task_id,revision,source_code,passed,total,feedback,assistance,reported_minutes) VALUES(?,?,?,?,?,?,?,?,?)",attempt,t.id(),t.revision(),r.code(),passed,t.total(),feedback,assistance,r.reportedMinutes());
   return new Result(attempt,passed,t.total(),feedback);
  }finally{slot.release();}
 }
 public record Task(String id,String title,String nodeId,String description,String sampleInput,String sampleOutput,List<List<String>> cases,String solution,String revision,int total){}
 public record Delayed(String baseline,int delay,Task task){}
 public record Followup(String id,String baselineId,int delayDays,String dueAt,String state,History baseline,History firstAttempt,PublicTask question){}
 public record PublicTask(String id,String title,String nodeId,String description,String sampleInput,String sampleOutput,int total){}
 public record Catalog(boolean enabled,List<PublicTask> tasks){}
 public record Submission(@NotBlank @Size(max=5000) String code,String assistance,@Min(1) @Max(600) Integer reportedMinutes){public Submission(String code){this(code,null,null);}}
 public record Result(String id,int passed,int total,String feedback){}
 public record History(String id,String taskId,String revision,int passed,int total,String createdAt,String assistance,Integer reportedMinutes){}
}
