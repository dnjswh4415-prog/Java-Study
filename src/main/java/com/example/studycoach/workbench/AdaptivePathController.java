package com.example.studycoach.workbench;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/workbench/adaptive-path")
public class AdaptivePathController {
 private final AdaptivePathService service;
 public AdaptivePathController(AdaptivePathService service){this.service=service;}
 @GetMapping public ResponseEntity<AdaptivePathService.Catalog> catalog(){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.catalog());}
 @GetMapping("/{target}") public ResponseEntity<AdaptivePathService.Plan> plan(@PathVariable String target,@RequestParam(defaultValue="4") int depth,@RequestParam(defaultValue="true") boolean skipConfirmed){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.plan(target,depth,skipConfirmed));}
}
