package com.example.reservation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/coupons/claims")
public class ReservationController{
 private final ReservationService service;
 public ReservationController(ReservationService service){this.service=service;}
 @PostMapping @ResponseStatus(HttpStatus.CREATED)
 public ReservationView create(@Valid @RequestBody Request r){return service.reserve(r.productId(),r.quantity(),r.requestKey());}
 public record Request(@NotNull @Positive Long productId,@NotNull @Min(1) @Max(1) Integer quantity,@NotBlank @Pattern(regexp="customer-[0-9]{1,12}") String requestKey){}
}
