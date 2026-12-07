package com.example.studycoach.workbench;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/workbench/daily-learning")
public class DailyLearningController{
 private final DailyLearningService service;public DailyLearningController(DailyLearningService service){this.service=service;}
 @GetMapping public DailyLearningService.Dashboard get(){return service.dashboard();}
 @PostMapping public DailyLearningService.Plan create(@Valid @RequestBody Create r){return service.create(r.minutes(),r.target());}
 @PutMapping("/steps/{id}") public DailyLearningService.Plan mark(@PathVariable String id,@Valid @RequestBody Mark r){return service.mark(id,r.done(),r.day());}
 public record Create(@NotNull @Min(30) @Max(120) Integer minutes,@Size(max=80) String target){}
 public record Mark(@NotNull Boolean done,@Size(max=10) String day){public Mark(Boolean done){this(done,null);}}
}
