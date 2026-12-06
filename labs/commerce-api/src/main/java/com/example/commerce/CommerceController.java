package com.example.commerce;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController
@RequestMapping("/api")
public class CommerceController {
 private final CommerceService service;
 private final AuthSessions sessions;
 public CommerceController(CommerceService service,AuthSessions sessions){this.service=service;this.sessions=sessions;}
 @PostMapping("/auth/register") @ResponseStatus(HttpStatus.CREATED) Member register(@Valid @RequestBody Register r){return service.register(r);}
 @PostMapping("/auth/login") org.springframework.http.ResponseEntity<Token> login(@Valid @RequestBody Login r){return org.springframework.http.ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore()).body(service.login(r));}
 @PostMapping("/auth/refresh") org.springframework.http.ResponseEntity<Token> refresh(@Valid @RequestBody Refresh r){return org.springframework.http.ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore()).body(sessions.refresh(r.refreshToken()));}
 @PostMapping("/auth/logout") @ResponseStatus(HttpStatus.NO_CONTENT) void logout(@AuthenticationPrincipal Jwt jwt){sessions.revoke(jwt);}
 @GetMapping("/members/me") Member me(@AuthenticationPrincipal Jwt jwt){return service.member(id(jwt));}
 @PatchMapping("/members/me") Member profile(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody Profile r){return service.profile(id(jwt),r.displayName());}
 @PostMapping("/admin/products") @ResponseStatus(HttpStatus.CREATED) Product create(@Valid @RequestBody CreateProduct r){return service.create(r);}
 @PatchMapping("/admin/products/{id}") Product update(@PathVariable long id,@Valid @RequestBody UpdateProduct r){return service.update(id,r);}
 @DeleteMapping("/admin/products/{id}") Product deactivate(@PathVariable long id){return service.deactivate(id);}
 @GetMapping("/products") List<Product> products(@RequestParam(defaultValue="0") @Min(0) @Max(10000) int page,@RequestParam(defaultValue="20") @Min(1) @Max(50) int size){return service.products(page,size);}
 @PostMapping("/orders") Order order(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody CreateOrder r){return service.order(id(jwt),r);}
 @GetMapping("/orders/{id}") Order getOrder(@AuthenticationPrincipal Jwt jwt,@PathVariable long id){return service.getOrder(id(jwt),id);}
 @PostMapping("/orders/{id}/pay") Payment pay(@AuthenticationPrincipal Jwt jwt,@PathVariable long id,@Valid @RequestBody Pay r){return service.pay(id(jwt),id,r);}
 private static long id(Jwt jwt){return Long.parseLong(jwt.getSubject());}
 public record Register(@NotBlank @Pattern(regexp="[a-z0-9_]{3,40}") String username,@NotBlank @Size(min=8,max=72) String password,@NotBlank @Size(max=80) String displayName){}
 public record Login(@NotBlank @Size(max=40) String username,@NotBlank @Size(max=72) String password){}
 public record Profile(@NotBlank @Size(max=80) String displayName){}
 public record CreateProduct(@NotBlank @Pattern(regexp="[A-Z0-9_-]{1,40}") String sku,@NotBlank @Size(max=120) String name,@NotNull @Min(1) @Max(1000000000) Long price,@NotNull @Min(0) @Max(1000000) Integer stock){}
 public record UpdateProduct(@NotBlank @Size(max=120) String name,@NotNull @Min(1) @Max(1000000000) Long price){}
 public record CreateOrder(@NotNull @Positive Long productId,@NotNull @Min(1) @Max(1000000) Integer quantity,@NotBlank @Pattern(regexp="[a-z0-9_-]{1,80}") String requestKey){}
 public record Pay(@NotBlank @Pattern(regexp="[a-z0-9_-]{1,80}") String requestKey,@NotNull @Positive Long amount){}
 public record Member(long id,String username,String displayName,String role){}
 public record Refresh(@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{43}") String refreshToken){}
 public record Token(String accessToken,long expiresIn,String refreshToken){}
 public record Product(long id,String sku,String name,long price,int stock,boolean active){}
 public record Order(long id,long memberId,long productId,int quantity,long unitPrice,long total,String status){}
 public record Payment(long id,long orderId,long amount,String status){}
}
