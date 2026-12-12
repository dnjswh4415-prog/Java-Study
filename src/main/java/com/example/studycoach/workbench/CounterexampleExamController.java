package com.example.studycoach.workbench;

import com.example.studycoach.grader.DockerSandbox;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.Semaphore;
import static org.springframework.http.HttpStatus.*;

/** Fixed synthetic defects, learner-supplied data only, separate from implementation scores. */
@RestController @RequestMapping("/api/workbench/counterexample-exam")
public class CounterexampleExamController {
 private final DockerSandbox sandbox;
 private final Map<String,Fixture> fixtures;
 private final Semaphore slot=new Semaphore(1);
 public CounterexampleExamController(DockerSandbox sandbox,ObjectMapper mapper)throws IOException{
  this.sandbox=sandbox;
  List<BlankExamController.Task> tasks;
  try(var in=new ClassPathResource("blank-exam/tasks.json").getInputStream()){
   tasks=mapper.readValue(in,new TypeReference<List<BlankExamController.Task>>(){});
  }
  var wallet=tasks.stream().filter(t->t.id().equals("wallet-transfer-ledger")).findFirst().orElseThrow();
  var job=tasks.stream().filter(t->t.id().equals("job-lease-state")).findFirst().orElseThrow();
  var m=new LinkedHashMap<String,Fixture>();
  add(m,wallet,"done.get(k).equals(req)?\"REPLAY\":\"CONFLICT\"","\"REPLAY\"","wallet-key");
  add(m,job,"if(complete.contains(j)||o!=null&&!o.equals(w))","if(o!=null&&!o.equals(w))","job-state");
  fixtures=Collections.unmodifiableMap(m);
 }
 private static void add(Map<String,Fixture> m,BlankExamController.Task task,String original,String replacement,String id){
  if(task.solution().indexOf(original)<0||task.solution().indexOf(original)!=task.solution().lastIndexOf(original))throw new IllegalStateException("invalid mutation "+id);
  String mutant=task.solution().replace(original,replacement);
  m.put(id,new Fixture(new PublicTask(id,task.title(),task.description(),mutant),task.solution()));
 }
 @GetMapping public Catalog catalog(){return new Catalog(sandbox.enabled(),fixtures.values().stream().map(Fixture::question).toList());}
 @PostMapping("/{id}") public Result run(@PathVariable String id,@RequestBody Request request){
  var f=fixtures.get(id);if(f==null)throw new ResponseStatusException(NOT_FOUND);
  if(request==null||request.input()==null||request.expectedOutput()==null||request.expectedOutput().isBlank()||
    request.input().getBytes(StandardCharsets.UTF_8).length>3000||request.expectedOutput().getBytes(StandardCharsets.UTF_8).length>3000||
    !validInput(id,request.input()))throw new ResponseStatusException(BAD_REQUEST,"입력 형식 및 범위를 확인하세요.");
  if(!sandbox.enabled())throw new ResponseStatusException(SERVICE_UNAVAILABLE);
  if(!slot.tryAcquire())throw new ResponseStatusException(TOO_MANY_REQUESTS);
  try{
   var actual=sandbox.run(DockerSandbox.Kind.JAVA,f.reference(),"",request.input());
   var defective=sandbox.run(DockerSandbox.Kind.JAVA,f.question().candidate(),"",request.input());
   if(actual.exitCode()!=0||defective.exitCode()!=0||actual.output()==null||defective.output()==null)
    return new Result("UNSCORED",null,null,null,null,"격리 실행 실패. 시험 결과로 집계하지 않습니다.");
   String reference=normalize(actual.output()),candidate=normalize(defective.output());
   boolean prediction=reference.equals(normalize(request.expectedOutput())),counterexample=!reference.equals(candidate);
   return new Result(prediction&&counterexample?"PASS":"REVISIT",prediction,counterexample,reference,candidate,
      "고정 참고 프로그램과 의도적으로 결함을 넣은 프로그램의 실제 출력 비교입니다. AI가 생성한 실제 코드는 아닙니다. 독립 구현 점수나 일반적 코드 검토 역량으로 환산하지 않습니다.");
  }finally{slot.release();}
 }
 static boolean validInput(String id,String input){
  try(var s=new Scanner(input)){
   if(id.equals("wallet-key")){
    if(!within(s.next(),0,100000)||!within(s.next(),0,100000))return false;
    int n=count(s.next());
    for(int i=0;i<n;i++)if(!key(s.next())||!Set.of("A","B").contains(s.next())||!within(s.next(),-100000,100000))return false;
   }else if(id.equals("job-state")){
    int n=count(s.next());
    for(int i=0;i<n;i++)if(!Set.of("CLAIM","RELEASE","COMPLETE").contains(s.next())||!key(s.next())||!key(s.next()))return false;
   }else return false;
   return !s.hasNext();
  }catch(IllegalArgumentException|NoSuchElementException e){return false;}
 }
 private static boolean key(String s){return s.matches("[A-Za-z0-9_-]{1,40}");}
 private static boolean within(String s,int lo,int hi){if(!s.matches("-?[0-9]{1,6}"))return false;int v=Integer.parseInt(s);return v>=lo&&v<=hi;}
 private static int count(String s){if(!within(s,0,100))throw new IllegalArgumentException();return Integer.parseInt(s);}
 private static String normalize(String s){return s.replace("\r\n","\n").strip();}
 private record Fixture(PublicTask question,String reference){}
 public record PublicTask(String id,String title,String requirements,String candidate){}
 public record Catalog(boolean enabled,List<PublicTask> tasks){}
 public record Request(String input,String expectedOutput){}
 public record Result(String status,Boolean predictionCorrect,Boolean counterexampleFound,String referenceOutput,String candidateOutput,String notice){}
}
