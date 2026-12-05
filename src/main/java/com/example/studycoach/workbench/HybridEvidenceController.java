package com.example.studycoach.workbench;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController
@RequestMapping("/api/workbench/grounded/hybrid")
public class HybridEvidenceController {
 private final HybridEvidenceService service;
 public HybridEvidenceController(HybridEvidenceService service){this.service=service;}
 @GetMapping("/status") public ResponseEntity<Map<String,Boolean>> status(){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("enabled",service.enabled()));}
 @PostMapping("/search") public ResponseEntity<HybridEvidenceService.Result> search(@Valid @RequestBody Request req){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.search(req.domain(),req.question()));}
 public record Request(@NotBlank @Size(max=16) String domain,@NotBlank @Size(max=500) String question,@NotNull @AssertTrue Boolean consentToEmbedding){}
}
