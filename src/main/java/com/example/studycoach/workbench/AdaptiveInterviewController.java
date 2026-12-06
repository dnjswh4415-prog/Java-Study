package com.example.studycoach.workbench;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/workbench/adaptive-interviews")
public class AdaptiveInterviewController{
 private final AdaptiveInterviewService service;
 public AdaptiveInterviewController(AdaptiveInterviewService service){this.service=service;}
 @GetMapping public AdaptiveInterviewService.Catalog catalog(){return service.catalog();}
 @GetMapping("/{id}") public AdaptiveInterviewService.Session get(@PathVariable String id){return service.session(id);}
 @PostMapping public AdaptiveInterviewService.Session start(@Valid @RequestBody Start r){return service.start(r.domain(),r.caseId());}
 @PostMapping("/{id}/answer") public AdaptiveInterviewService.Session answer(@PathVariable String id,@Valid @RequestBody Answer r){return service.answer(id,r.answer(),r.confidence());}
 @PostMapping("/{id}/followup") public AdaptiveInterviewService.Session followup(@PathVariable String id,@Valid @RequestBody Followup r){return service.followup(id,r.answer(),r.expectedQuestion());}
 @PostMapping("/{id}/assess") public AdaptiveInterviewService.Session assess(@PathVariable String id,@Valid @RequestBody Assess r){return service.assess(id,r.accuracy(),r.reasoning(),r.application(),r.verification());}
 public record Start(@NotBlank String domain,@Size(max=80) String caseId){}
 public record Answer(@NotBlank @Size(max=3000) String answer,@NotBlank String confidence){}
 public record Followup(@NotBlank @Size(max=3000) String answer,@NotBlank @Size(max=2000) String expectedQuestion){}
 public record Assess(@NotNull @Min(0) @Max(2) Integer accuracy,@NotNull @Min(0) @Max(2) Integer reasoning,@NotNull @Min(0) @Max(2) Integer application,@NotNull @Min(0) @Max(2) Integer verification){}
}
