package com.example.evolution;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;
@Configuration
public class SecurityConfig {
 static final String ISSUER="commerce-evolution-local";
 @Bean SecretKey jwtKey()throws Exception{var g=KeyGenerator.getInstance("HmacSHA256");g.init(256);return g.generateKey();}
 @Bean JwtEncoder jwtEncoder(SecretKey key){return new NimbusJwtEncoder(new ImmutableSecret<>(key));}
 @Bean SecurityFilterChain security(HttpSecurity http)throws Exception{
  // TODO V3: validate signed bearer JWT; protect me/admin with correct authority.
  // Preserve V1/V2 public endpoints and deny everything else until implemented.
  return http.csrf(c->c.disable()).sessionManagement(s->s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
   .authorizeHttpRequests(a->a.requestMatchers(HttpMethod.GET,"/api/products","/api/products/**").permitAll()
   .requestMatchers(HttpMethod.POST,"/api/members","/api/members/login").permitAll().anyRequest().denyAll()).build();
 }
}
