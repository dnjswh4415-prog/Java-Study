package com.example.studycoach.workbench;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/workbench/curriculum-history")
public class CurriculumHistoryController{
 private final CurriculumHistoryService service;
 public CurriculumHistoryController(CurriculumHistoryService service){this.service=service;}
 @GetMapping public ResponseEntity<List<CurriculumHistoryService.Summary>> history(){return response(service.history());}
 @GetMapping("/{id}") public ResponseEntity<CurriculumHistoryService.Saved> get(@PathVariable String id){return response(service.get(id));}
 @PostMapping public ResponseEntity<CurriculumHistoryService.Saved> create(@Valid @RequestBody Create r){return response(service.create(r.target(),r.days(),r.minutes(),r.skipObserved()));}
 @PostMapping("/{id}/replan") public ResponseEntity<CurriculumHistoryService.Saved> replan(@PathVariable String id,@Valid @RequestBody Replan r){return response(service.replan(id,r.days(),r.minutes(),r.skipObserved()));}
 @PutMapping("/{id}/days/{day}") public ResponseEntity<CurriculumHistoryService.Saved> mark(@PathVariable String id,@PathVariable String day,@Valid @RequestBody Mark r){return response(service.mark(id,day,r.done()));}
 private static <T> ResponseEntity<T> response(T body){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);}
 public record Create(@Size(max=80) String target,@NotNull Integer days,@NotNull Integer minutes,boolean skipObserved){}
 public record Replan(@NotNull Integer days,@NotNull Integer minutes,boolean skipObserved){}
 public record Mark(@NotNull Boolean done){}
}
