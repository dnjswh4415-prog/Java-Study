package com.example.studycoach.workbench;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.web.server.ResponseStatusException;
@RestController
@RequestMapping("/api/workbench/retention/semantic")
public class RetentionAutoApplyController {
 private final RetentionSemanticController evaluator;private final RetentionAssessmentStore store;private final RetentionService retention;
 public RetentionAutoApplyController(RetentionSemanticController evaluator,RetentionAssessmentStore store,RetentionService retention){this.evaluator=evaluator;this.store=store;this.retention=retention;}
 @PostMapping("/evaluate-and-review") public Outcome apply(@Valid @RequestBody RetentionSemanticController.Request req)throws java.io.IOException{
  var current=retention.session(req.sessionId()).items().stream().filter(i->i.rating()==null).findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.CONFLICT));
  if(current.position()!=req.position()||current.answer()==null)throw new ResponseStatusException(HttpStatus.CONFLICT,"현재 답안만 평가할 수 있습니다.");
  var reply=evaluator.evaluate(req).getBody();
  var verdict=reply.assessment().verdict();
  if(!java.util.Set.of("AGAIN","HARD").contains(verdict))return new Outcome(reply,null,"GOOD/UNCERTAIN은 직접 평가해야 합니다.");
  return new Outcome(reply,store.apply(req.sessionId(),req.position(),reply.model(),reply.assessment()),"동의한 보수적 AI 평가로 다음 날 복습을 등록했습니다. 숙련도 성공은 자동 반영하지 않습니다.");
 }
 public record Outcome(RetentionSemanticController.Reply reply,RetentionService.Session session,String notice){}
}
