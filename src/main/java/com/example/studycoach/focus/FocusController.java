package com.example.studycoach.focus;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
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
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/** Loopback-only learning API. No authentication; do not deploy as a public service. */
@RestController
@RequestMapping("/api/focus")
public class FocusController {
    private final FocusService service;

    public FocusController(FocusService service) {
        this.service = service;
    }

    @GetMapping("/current")
    public Current current() { return new Current(service.current()); }

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public FocusService.Session start(@Valid @RequestBody StartRequest request) {
        return service.start(request.goal(), request.focusMinutes(), request.breakMinutes());
    }

    @PostMapping("/sessions/{id}/pause")
    public FocusService.Session pause(@PathVariable long id) { return service.act(id, FocusService.Action.PAUSE); }

    @PostMapping("/sessions/{id}/resume")
    public FocusService.Session resume(@PathVariable long id) { return service.act(id, FocusService.Action.RESUME); }

    @PostMapping("/sessions/{id}/skip-break")
    public FocusService.Session skipBreak(@PathVariable long id) { return service.act(id, FocusService.Action.SKIP_BREAK); }

    @PostMapping("/sessions/{id}/stop")
    public FocusService.Session stop(@PathVariable long id) { return service.act(id, FocusService.Action.STOP); }

    @GetMapping("/history")
    public List<FocusService.Session> history(@RequestParam(defaultValue = "10") int limit) {
        if (limit < 1 || limit > 30) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "조회 수는 1~30이어야 합니다.");
        return service.history(limit);
    }

    @GetMapping("/stats")
    public FocusService.Stats stats() { return service.stats(); }

    public record StartRequest(@NotBlank @Size(min = 2, max = 120) String goal,
                               @Min(5) @Max(120) int focusMinutes,
                               @Min(1) @Max(30) int breakMinutes) {}
    public record Current(FocusService.Session session) {}
}
