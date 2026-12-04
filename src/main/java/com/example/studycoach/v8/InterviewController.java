package com.example.studycoach.v8;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v8/interviews")
public class InterviewController {
    private final InterviewService interviews;

    public InterviewController(InterviewService interviews) { this.interviews = interviews; }

    @GetMapping("/availability")
    public InterviewService.Availability availability() { return interviews.availability(); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InterviewService.Interview start(@Valid @RequestBody StartRequest request) {
        return interviews.start(request.conceptId());
    }

    @PostMapping("/{id}/answer")
    public InterviewService.Interview answer(@PathVariable long id, @Valid @RequestBody AnswerRequest request) {
        return interviews.answer(id, request.answer());
    }

    @GetMapping
    public List<InterviewService.Summary> history(@RequestParam(defaultValue = "10") int limit) {
        return interviews.history(limit);
    }

    @GetMapping("/{id}")
    public InterviewService.Interview get(@PathVariable long id) { return interviews.get(id); }

    public record StartRequest(@NotNull @Min(1) Long conceptId,
                               @NotNull @AssertTrue Boolean consentToExternalAI) {}
    public record AnswerRequest(@NotBlank @Size(min = 20, max = 2000) String answer,
                                @NotNull @AssertTrue Boolean consentToExternalAI) {}
}
