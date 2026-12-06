package com.example.commerce;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/orders/{id}/pg")
public class PgPaymentController {
 private final PgPaymentService service;private final PgRefundService refunds;
 public PgPaymentController(PgPaymentService service,PgRefundService refunds){this.service=service;this.refunds=refunds;}
 private long member(Jwt jwt){return Long.parseLong(jwt.getSubject());}
 @PostMapping("/prepare") public PgPaymentService.Prepared prepare(@AuthenticationPrincipal Jwt jwt,@PathVariable long id){return service.prepare(member(jwt),id);}
 @PostMapping("/confirm") public PgPaymentService.Prepared confirm(@AuthenticationPrincipal Jwt jwt,@PathVariable long id,@Valid @RequestBody Confirm r){return service.confirm(member(jwt),id,r.orderId(),r.paymentKey(),r.amount());}
 @PostMapping("/reconcile") public PgPaymentService.Prepared reconcile(@AuthenticationPrincipal Jwt jwt,@PathVariable long id){return service.reconcile(member(jwt),id);}
 @GetMapping("/refund") public PgRefundService.Result refundState(@AuthenticationPrincipal Jwt jwt,@PathVariable long id){return refunds.state(member(jwt),id);}
 @PostMapping("/refund") public PgRefundService.Result refund(@AuthenticationPrincipal Jwt jwt,@PathVariable long id,@Valid @RequestBody Cancel r){return refunds.cancel(member(jwt),id,r.reason());}
 @PostMapping("/refund/reconcile") public PgRefundService.Result reconcileRefund(@AuthenticationPrincipal Jwt jwt,@PathVariable long id){return refunds.reconcile(member(jwt),id);}
 public record Cancel(@NotBlank @Size(max=120) String reason){}
 public record Confirm(@NotBlank @Pattern(regexp="study-[a-f0-9-]{36}") String orderId,@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{1,200}") String paymentKey,@NotNull @Positive Long amount){}
}
