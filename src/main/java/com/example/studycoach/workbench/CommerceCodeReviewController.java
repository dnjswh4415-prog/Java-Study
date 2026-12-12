package com.example.studycoach.workbench;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/workbench/commerce-evolution/code-review")
public class CommerceCodeReviewController {
 private final CommerceCodeReviewService service;
 public CommerceCodeReviewController(CommerceCodeReviewService service){this.service=service;}
 @PostMapping("/preview") public ResponseEntity<CommerceCodeReviewService.Preview> preview(@RequestBody CommerceCodeReviewService.Selection selection){
  return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.preview(selection));
 }
 @PostMapping public ResponseEntity<CommerceCodeReviewService.Review> review(@RequestBody CommerceCodeReviewService.Request request){
  return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.review(request));
 }
}
