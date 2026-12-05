package com.example.studycoach.workbench;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController
@RequestMapping("/api/workbench/retention")
public class RetentionController {
 private final RetentionService service;
 public RetentionController(RetentionService service){this.service=service;}
 @GetMapping public RetentionService.Catalog catalog(){return service.catalog();}
 @GetMapping("/history") public List<RetentionService.History> history(){return service.history();}
 @PostMapping("/sessions") public RetentionService.Session start(@Valid @RequestBody Start r){return service.start(r.domain(),r.count(),r.mode(),r.nodeId());}
 @GetMapping("/sessions/{id}") public RetentionService.Session session(@PathVariable String id){return service.session(id);}
 @PostMapping("/sessions/{id}/answer") public RetentionService.Session answer(@PathVariable String id,@Valid @RequestBody Answer r){return service.answer(id,r.position(),r.answer());}
 @PostMapping("/sessions/{id}/rate") public RetentionService.Session rate(@PathVariable String id,@Valid @RequestBody Rate r){return service.rate(id,r.position(),r.rating());}
 public record Start(@NotBlank String domain,@Min(1) @Max(30) int count,@NotBlank String mode,@Size(max=80) String nodeId){}
 public record Answer(@Min(0) int position,@NotBlank @Size(max=3000) String answer){}
 public record Rate(@Min(0) int position,@NotBlank String rating){}
}
