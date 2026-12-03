package com.example.studycoach.ai;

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
@RequestMapping("/api/ai/meetings")
public class MeetingController {
    private final MeetingService service;

    public MeetingController(MeetingService service) { this.service = service; }

    @GetMapping("/availability")
    public MeetingService.Availability availability() { return service.availability(); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MeetingService.Meeting create(@Valid @RequestBody MeetingRequest request) {
        return service.create(request.conceptId(), request.question());
    }

    @GetMapping
    public List<MeetingService.MeetingSummary> history(@RequestParam(defaultValue = "10") int limit) {
        return service.history(limit);
    }

    @GetMapping("/{id}")
    public MeetingService.Meeting get(@PathVariable long id) { return service.get(id); }

    public record MeetingRequest(@NotNull @Min(1) Long conceptId,
                                 @NotBlank @Size(min = 8, max = 500) String question,
                                 @NotNull @AssertTrue Boolean consentToExternalAI) {}
}
