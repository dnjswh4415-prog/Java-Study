package com.example.reservation;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
public class ReservationController {
    private final ReservationService service;

    public ReservationController(ReservationService service) {
        this.service = service;
    }

    public record Request(@NotNull @Positive Long firstId, @NotNull @Positive Long secondId,
                          @NotNull @Min(1) @Max(1000) Integer quantity,
                          @NotNull @Pattern(regexp="[a-z0-9_-]{1,32}") String requestKey) {}

    @PostMapping("/api/bundles")
    @ResponseStatus(HttpStatus.CREATED)
    public ReservationService.Bundle create(@Valid @RequestBody Request request) {
        return service.reserve(request.firstId(), request.secondId(), request.quantity(), request.requestKey());
    }
}
