package com.example.studycoach.workbench;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import java.util.List;
@RestController @RequestMapping("/api/workbench/commerce-evolution/reviews")
public class CommerceReviewController {
 private final CommerceReviewService service;
 public CommerceReviewController(CommerceReviewService service){this.service=service;}
 @GetMapping public ResponseEntity<List<CommerceReviewService.Review>> reviews(){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.recommendations());}
}
