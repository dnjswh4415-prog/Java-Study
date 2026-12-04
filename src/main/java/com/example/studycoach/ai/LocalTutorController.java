package com.example.studycoach.ai;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/local-ai")
public class LocalTutorController {
    private final LocalTutorService service;

    public LocalTutorController(LocalTutorService service) { this.service = service; }

    @GetMapping("/availability")
    public LocalTutorService.Availability availability() { return service.availability(); }

    @PostMapping("/explanations")
    public LocalTutorService.Explanation explain(@Valid @RequestBody ExplainRequest request) {
        return service.explain(request.attemptId());
    }

    public record ExplainRequest(@NotNull @Min(1) Long attemptId) {}
}
