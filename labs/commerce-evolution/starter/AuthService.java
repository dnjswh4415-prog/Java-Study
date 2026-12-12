package com.example.evolution;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.NOT_IMPLEMENTED;
@Service
public class AuthService {
 public AuthService(MemberService members,org.springframework.security.oauth2.jwt.JwtEncoder encoder){}
 public String token(String email,String password){throw new ResponseStatusException(NOT_IMPLEMENTED,"TODO V3");}
}
