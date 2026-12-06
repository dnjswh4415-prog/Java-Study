package com.example.studycoach.workbench;
import com.example.studycoach.ai.OllamaClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.util.*;
import static org.springframework.http.HttpStatus.*;
@RestController
@RequestMapping("/api/workbench/spring-project/coach")
public class SpringProjectCoachController{
 private final SpringProjectController projects;private final OllamaClient ollama;private final ObjectMapper mapper;
 public SpringProjectCoachController(SpringProjectController projects,OllamaClient ollama,ObjectMapper mapper){this.projects=projects;this.ollama=ollama;this.mapper=mapper;}
 @GetMapping("/status") public Map<String,Boolean> status(){return Map.of("enabled",ollama.ready());}
 @PostMapping("/{attempt}") public Reply review(@PathVariable String attempt,@Valid @RequestBody Consent req)throws IOException{
  if(!Boolean.TRUE.equals(req.consent()))throw new ResponseStatusException(BAD_REQUEST);
  var stored=projects.detail(attempt);var c=projects.challenge(stored.challengeId());
  if(c.id().equals("seat-cancellation"))throw new ResponseStatusException(CONFLICT,"독립 응용 시험은 AI 코칭을 제공하지 않습니다.");
  if(!stored.revision().equals(c.revision())||stored.cases().size()!=stored.total())throw new ResponseStatusException(CONFLICT,"현재 버전의 상세 실행 결과가 필요합니다.");
  if(!ollama.ready())throw new ResponseStatusException(SERVICE_UNAVAILABLE);
  // No client-supplied test counts or current drafts. Only the immutable completed submission.
  var input=Map.of("challenge",c.title(),"requirements",c.requirements(),"engine",stored.engine(),"learnerCode",stored.files(),"serverObservation",Map.of("passed",stored.passed(),"total",stored.total(),"cases",stored.cases()),"officialLinks",c.sourceUrls(),"question",req.question()==null?"":req.question());
  var json=mapper.writeValueAsString(input);
  if(json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>18000)throw new ResponseStatusException(BAD_REQUEST,"코드/관찰이 로컬 모델 검토 범위를 넘습니다.");
  var reply=ollama.explainCourseWithUsage(WorkbenchCodeCoachController.SYSTEM+" 현재는 Spring MVC/JPA 멀티파일 프로젝트입니다. 서버 관찰에는 실제 선택한 DB 엔진과 계약별 결과가 있습니다. 실패 원인을 확정하지 말고 가설로 구분하세요. 주어진 링크 이외 출처를 만들지 마세요.",json);
  return new Reply(attempt,stored.engine(),stored.passed(),stored.total(),ollama.model(),WorkbenchCodeCoachController.parse(mapper,reply.text()),c.sourceUrls(),"저장된 제출 코드 기준 AI 의견. 테스트 실패 원인은 가설이며 의미 정확성은 검증되지 않았습니다.");
 }
 public record Consent(@NotNull @AssertTrue Boolean consent,@Size(max=400) String question){}
 public record Reply(String attemptId,String engine,int passed,int total,String model,WorkbenchCodeCoachController.Answer answer,List<String> sourceUrls,String notice){}
}
