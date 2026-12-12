package com.example.evolution;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
@RestController @RequestMapping("/api/members")
public class MemberController {
 private final MemberService service;
 public MemberController(MemberService service){this.service=service;}
 public record Credentials(String email,String password){}
 @PostMapping @ResponseStatus(HttpStatus.CREATED) public void register(@RequestBody Credentials body){service.register(body.email(),body.password());}
 @PostMapping("/login") @ResponseStatus(HttpStatus.NO_CONTENT) public void login(@RequestBody Credentials body){service.login(body.email(),body.password());}
}
