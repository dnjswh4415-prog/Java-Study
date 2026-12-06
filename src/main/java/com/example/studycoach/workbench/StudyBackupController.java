package com.example.studycoach.workbench;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/workbench/study-backup")
public class StudyBackupController{
 private final StudyBackupService service;public StudyBackupController(StudyBackupService service){this.service=service;}
 @PostMapping public StudyBackupService.Backup create(@Valid @RequestBody Consent r){if(!Boolean.TRUE.equals(r.consent()))throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST);return service.create();}
 public record Consent(@NotNull @AssertTrue Boolean consent){}
}
