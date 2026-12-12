package com.example.evolution;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;
@Configuration
public class SecurityConfig {
 static final String ISSUER="commerce-evolution-local";
 @Bean SecretKey jwtKey() throws Exception {var generator=KeyGenerator.getInstance("HmacSHA256");generator.init(256);return generator.generateKey();}
 @Bean JwtEncoder jwtEncoder(SecretKey key){return new NimbusJwtEncoder(new ImmutableSecret<>(key));}
 @Bean JwtDecoder jwtDecoder(SecretKey key){var decoder=NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();decoder.setJwtValidator(new org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(ISSUER), jwt->jwt.getExpiresAt()!=null&&jwt.getSubject()!=null&&!jwt.getSubject().isBlank()?org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.success():org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.failure(new org.springframework.security.oauth2.core.OAuth2Error("invalid_token"))));return decoder;}
 @Bean SecurityFilterChain security(HttpSecurity http)throws Exception{
  return http.csrf(c->c.disable()).sessionManagement(s->s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
   .authorizeHttpRequests(a->a.requestMatchers(HttpMethod.GET,"/api/products","/api/products/**").permitAll()
   .requestMatchers(HttpMethod.POST,"/api/members","/api/members/login","/api/auth/token").permitAll()
   .requestMatchers(HttpMethod.GET,"/api/auth/me").authenticated()
   .requestMatchers(HttpMethod.GET,"/api/admin/health").hasAuthority("SCOPE_admin")
   .requestMatchers(HttpMethod.POST,"/api/orders").hasAuthority("SCOPE_user")
   .requestMatchers(HttpMethod.GET,"/api/orders/*").hasAuthority("SCOPE_user")
   .anyRequest().denyAll()).oauth2ResourceServer(o->o.jwt(j->{})).build();
 }
}
