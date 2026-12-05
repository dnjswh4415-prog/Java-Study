package com.example.studycoach.workbench;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController
@RequestMapping("/api/workbench/unified-reviews")
public class UnifiedReviewController {
 private final UnifiedReviewService service;
 public UnifiedReviewController(UnifiedReviewService service){this.service=service;}
 @GetMapping public ResponseEntity<List<UnifiedReviewService.Entry>> reviews(){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.reviews());}
}
