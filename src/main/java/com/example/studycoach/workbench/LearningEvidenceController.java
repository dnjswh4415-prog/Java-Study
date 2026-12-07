package com.example.studycoach.workbench;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/workbench/learning-evidence")
public class LearningEvidenceController {
 private final LearningEvidenceService service;
 public LearningEvidenceController(LearningEvidenceService service){this.service=service;}
 @GetMapping public ResponseEntity<LearningEvidenceService.Report> report(@RequestParam(defaultValue="28") int days){
  return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.report(days));
 }
}
