package com.example.studycoach.workbench;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController
@RequestMapping("/api/workbench/study-activity")
public class StudyActivityController {
 private final StudyActivityService service;
 public StudyActivityController(StudyActivityService service){this.service=service;}
 @GetMapping public List<StudyActivityService.Observation> report(){return service.observations();}
 @PostMapping public StudyActivityService.Started start(@Valid @RequestBody Start r){return service.start(r.nodeId());}
 @PutMapping("/{id}") public void pulse(@PathVariable String id,@Valid @RequestBody Pulse r){service.pulse(id,r.kind(),r.active());}
 @DeleteMapping("/{id}") public void stop(@PathVariable String id){service.stop(id);}
 public record Start(@NotBlank @Size(max=80) String nodeId){}
 public record Pulse(@NotBlank @Size(max=20) String kind,@NotNull Boolean active){}
}
