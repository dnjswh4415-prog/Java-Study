package com.example.studycoach.workbench;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/workbench/learning-outcomes")
public class LearningOutcomeController {
 private final LearningOutcomeService service;
 public LearningOutcomeController(LearningOutcomeService service){this.service=service;}
 @GetMapping public ResponseEntity<LearningOutcomeService.Report> compare(@RequestParam(defaultValue="7") int days){
  return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.compare(days));
 }
}
