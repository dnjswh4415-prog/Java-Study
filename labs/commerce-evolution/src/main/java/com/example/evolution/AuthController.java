package com.example.evolution;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api")
public class AuthController {
 private final AuthService service;
 public AuthController(AuthService service){this.service=service;}
 @PostMapping("/auth/token") public ResponseEntity<Map<String,String>> token(@RequestBody MemberController.Credentials body){
  return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("accessToken",service.token(body.email(),body.password()),"tokenType","Bearer"));
 }
 @GetMapping("/auth/me") public Map<String,String> me(Authentication auth){return Map.of("email",auth.getName());}
 @GetMapping("/admin/health") public Map<String,String> admin(){return Map.of("status","ok");}
}
