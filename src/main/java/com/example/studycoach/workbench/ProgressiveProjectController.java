package com.example.studycoach.workbench;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController
@RequestMapping("/api/workbench/progressive-project")
public class ProgressiveProjectController {
 private final ProgressiveProjectService service;
 public ProgressiveProjectController(ProgressiveProjectService service){this.service=service;}
 @GetMapping public ResponseEntity<List<ProgressiveProjectService.Summary>> history(){return reply(service.history());}
 @PostMapping public ResponseEntity<ProgressiveProjectService.View> start(){return reply(service.start());}
 @GetMapping("/{id}") public ResponseEntity<ProgressiveProjectService.View> get(@PathVariable String id){return reply(service.get(id));}
 @PostMapping("/{id}/accept") public ResponseEntity<ProgressiveProjectService.View> accept(@PathVariable String id,@Valid @RequestBody Accept r){return reply(service.accept(id,r.stage(),r.checkpoint(),r.attemptId(),r.replaceH2()));}
 @PostMapping("/{id}/abandon") public ResponseEntity<ProgressiveProjectService.View> abandon(@PathVariable String id,@Valid @RequestBody Cursor r){return reply(service.abandon(id,r.stage(),r.checkpoint()));}
 private static <T> ResponseEntity<T> reply(T body){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);}
 public record Cursor(@NotNull @Min(0) @Max(3) Integer stage,@NotNull @PositiveOrZero Long checkpoint){}
 public record Accept(@NotNull @Min(0) @Max(3) Integer stage,@NotNull @PositiveOrZero Long checkpoint,@NotBlank @Size(max=36) String attemptId,boolean replaceH2){}
}
