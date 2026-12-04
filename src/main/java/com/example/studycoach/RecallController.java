package com.example.studycoach;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/recall")
public class RecallController {
    private final RecallService service;
    public RecallController(RecallService service) { this.service = service; }

    @GetMapping("/questions")
    public List<RecallService.Question> questions() { return service.questions(); }

    @PostMapping("/sessions")
    public RecallService.Session start(@Valid @RequestBody Start request) { return service.start(request.questionId()); }

    @GetMapping("/sessions/{id}")
    public RecallService.Session get(@PathVariable long id) { return service.get(id); }

    @PostMapping("/sessions/{id}/answer")
    public RecallService.Session answer(@PathVariable long id, @Valid @RequestBody Answer request) {
        return service.submit(id, request.answer());
    }

    @PostMapping("/sessions/{id}/assessment")
    public RecallService.Session assess(@PathVariable long id, @Valid @RequestBody Assessment request) {
        return service.assess(id, request.rating());
    }

    @GetMapping("/sessions")
    public List<RecallService.History> history(@RequestParam(defaultValue="20") int limit) {
        if (limit < 1 || limit > 50) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "기록 수는 1~50개입니다.");
        return service.history(limit);
    }

    public record Start(@NotNull @Min(1) Long questionId) {}
    public record Answer(@NotBlank @Size(max=3000) String answer) {}
    public record Assessment(@NotNull RecallService.Rating rating) {}
}
