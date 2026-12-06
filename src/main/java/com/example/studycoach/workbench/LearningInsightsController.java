package com.example.studycoach.workbench;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/workbench/insights")
public class LearningInsightsController {
    private final LearningInsightsService service;
    public LearningInsightsController(LearningInsightsService service) {this.service=service;}
    @GetMapping
    public ResponseEntity<LearningInsightsService.Dashboard> dashboard(){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.dashboard());
    }
}
