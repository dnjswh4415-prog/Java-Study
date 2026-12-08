package com.example.studycoach.workbench;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController
@RequestMapping("/api/workbench/guided-learning")
public class GuidedLearningController {
 private final GuidedLearningService service;
 public GuidedLearningController(GuidedLearningService service){this.service=service;}
 @GetMapping public ResponseEntity<List<GuidedLearningService.Summary>> history(){return reply(service.history());}
 @GetMapping("/{id}") public ResponseEntity<GuidedLearningService.View> get(@PathVariable String id){return reply(service.get(id));}
 @PostMapping public ResponseEntity<GuidedLearningService.View> start(){return reply(service.start());}
 @PostMapping("/{id}/submit") public ResponseEntity<GuidedLearningService.View> submit(@PathVariable String id,@Valid @RequestBody Submit r){return reply(service.submit(id,r.stepIndex(),r.answers(),r.note()));}
 @PostMapping("/{id}/abandon") public ResponseEntity<GuidedLearningService.View> abandon(@PathVariable String id,@Valid @RequestBody Abandon r){return reply(service.abandon(id,r.stepIndex()));}
 private static <T> ResponseEntity<T> reply(T data){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(data);}
 public record Submit(@NotNull @Min(0) @Max(7) Integer stepIndex,@Size(max=2) List<@Min(0) @Max(2) Integer> answers,@Size(max=2000) String note){}
 public record Abandon(@NotNull @Min(0) @Max(7) Integer stepIndex){}
}
