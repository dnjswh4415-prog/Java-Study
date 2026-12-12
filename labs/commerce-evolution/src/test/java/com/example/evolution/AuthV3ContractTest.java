package com.example.evolution;
import java.time.Instant;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;
class AuthV3ContractTest extends EvolutionContractSupport {
 @Autowired ObjectMapper mapper;
 @Autowired JwtEncoder encoder;
 static final String PASSWORD="correct-horse-123";
 String register()throws Exception{
  String email=UUID.randomUUID()+"@example.com";
  mvc.perform(post("/api/members").contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("email",email,"password",PASSWORD,"role","ADMIN")))).andExpect(status().isCreated());
  return email;
 }
 String token(String email)throws Exception{
  var response=mvc.perform(post("/api/auth/token").contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("email",email.toUpperCase(Locale.ROOT),"password",PASSWORD)))).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store")).andExpect(jsonPath("$.tokenType").value("Bearer")).andReturn().getResponse();
  return mapper.readTree(response.getContentAsString()).path("accessToken").asText();
 }
 String signed(String issuer,Instant expires,String scope){
  var builder=JwtClaimsSet.builder().issuer(issuer).subject("fixture@example.com").issuedAt(Instant.now().minusSeconds(600)).claim("scope",scope);
  if(expires!=null)builder.expiresAt(expires);
  return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),builder.build())).getTokenValue();
 }
 @Test void issuedTokenIdentifiesAuthenticatedMember()throws Exception{
  String email=register(),token=token(email);
  assertEquals(3,token.split("\\.").length);
  mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+token)).andExpect(status().isOk()).andExpect(jsonPath("$.email").value(email));
 }
 @Test void anonymousAndMalformedTokenAreRejected()throws Exception{
  mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
  mvc.perform(get("/api/auth/me").header("Authorization","Bearer invalid")).andExpect(status().isUnauthorized());
 }
 @Test void badCredentialsCannotIssueToken()throws Exception{
  String email=register();
  mvc.perform(post("/api/auth/token").contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("email",email,"password","incorrect-password")))).andExpect(status().isUnauthorized());
 }
 @Test void registeredUserCannotEscalateToAdmin()throws Exception{
  mvc.perform(get("/api/admin/health").header("Authorization","Bearer "+token(register()))).andExpect(status().isForbidden());
 }
 @Test void signedAdminFixtureCanAccessAdmin()throws Exception{
  mvc.perform(get("/api/admin/health").header("Authorization","Bearer "+signed("commerce-evolution-local",Instant.now().plusSeconds(300),"admin"))).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ok"));
 }
 @Test void expiredWrongIssuerAndMissingExpiryAreRejected()throws Exception{
  for(String token:List.of(signed("commerce-evolution-local",Instant.now().minusSeconds(180),"user"),signed("wrong-issuer",Instant.now().plusSeconds(300),"user"),signed("commerce-evolution-local",null,"user")))
   mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+token)).andExpect(status().isUnauthorized());
 }
 @Test void modifiedSignatureIsRejected()throws Exception{
  String token=token(register());int index=token.lastIndexOf('.')+1;
  String modified=token.substring(0,index)+(token.charAt(index)=='A'?'B':'A')+token.substring(index+1);
  mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+modified)).andExpect(status().isUnauthorized());
 }
}
