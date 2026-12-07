package com.example.studycoach.workbench;

import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/workbench/long-term-curriculum")
public class LongTermCurriculumController {
 private final LongTermCurriculumService service;
 public LongTermCurriculumController(LongTermCurriculumService service){this.service=service;}
 @GetMapping public ResponseEntity<LongTermCurriculumService.Roadmap> preview(
  @RequestParam(required=false) String target,
  @RequestParam(defaultValue="14") int days,
  @RequestParam(defaultValue="60") int minutes,
  @RequestParam(defaultValue="false") boolean skipObserved){
  return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.preview(target,days,minutes,skipObserved));
 }
}
