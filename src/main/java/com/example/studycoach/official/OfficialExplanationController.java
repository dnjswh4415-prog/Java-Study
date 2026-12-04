package com.example.studycoach.official;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v3/evidence")
public class OfficialExplanationController {
    private final OfficialExplanationService service;
    public OfficialExplanationController(OfficialExplanationService service) { this.service = service; }

    @PostMapping("/explain")
    public OfficialExplanationService.Explanation explain(@Valid @RequestBody OfficialExplanationService.Request request) {
        return service.explain(request);
    }
}
