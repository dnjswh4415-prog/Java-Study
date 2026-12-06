package com.example.reservation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/reservations")
public class ReservationController{
 private final ReservationService service;
 public ReservationController(ReservationService service){this.service=service;}
 @PostMapping @ResponseStatus(HttpStatus.CREATED)
 public ReservationView create(@Valid @RequestBody Request r){return service.reserve(r.productId(),r.quantity(),r.requestKey());}
 public record Request(@NotNull @Positive Long productId,@NotNull @Positive @Max(1000) Integer quantity,@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{1,64}") String requestKey){}
}
