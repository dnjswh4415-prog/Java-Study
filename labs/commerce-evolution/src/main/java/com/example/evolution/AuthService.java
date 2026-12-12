package com.example.evolution;
import java.time.Instant;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
@Service
public class AuthService {
 private final MemberService members;
 private final JwtEncoder encoder;
 public AuthService(MemberService members,JwtEncoder encoder){this.members=members;this.encoder=encoder;}
 public String token(String email,String password){
  members.login(email,password);
  var now=Instant.now();
  var claims=JwtClaimsSet.builder().issuer(SecurityConfig.ISSUER).subject(email.strip().toLowerCase(Locale.ROOT)).issuedAt(now).expiresAt(now.plusSeconds(900)).claim("scope","user").build();
  return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),claims)).getTokenValue();
 }
}
