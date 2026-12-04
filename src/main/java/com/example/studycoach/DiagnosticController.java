package com.example.studycoach;

import com.example.studycoach.ai.DiagnosticGuideService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/diagnostics")
public class DiagnosticController {
    private final DiagnosticService service;
    private final DiagnosticGuideService guides;

    public DiagnosticController(DiagnosticService service, DiagnosticGuideService guides) {
        this.service = service;
        this.guides = guides;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DiagnosticService.Session start() { return service.start(); }

    @GetMapping("/{id}")
    public DiagnosticService.Session get(@PathVariable long id) { return service.get(id); }

    @PostMapping("/{id}/submit")
    public DiagnosticService.Session submit(@PathVariable long id,
                                            @Valid @RequestBody Submission submission) {
        return service.submit(id, submission.answers().stream()
                .map(a -> new DiagnosticService.Answer(a.questionId(), a.choice())).toList());
    }

    @PostMapping("/{id}/ai-guide")
    public DiagnosticGuideService.Guide explain(@PathVariable long id) { return guides.explain(id); }

    public record Submission(@NotNull @Size(min = 3, max = 3) List<@Valid Answer> answers) {}
    public record Answer(@NotNull @Min(1) Long questionId,
                         @NotNull @Min(1) @Max(4) Integer choice) {}
}
