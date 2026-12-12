package com.example.evolution;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
class MemberV2ContractTest extends EvolutionContractSupport {
 @Autowired MemberRepository members;
 @Autowired ObjectMapper mapper;
 private static final String PASSWORD="correct-horse-123";
 private String email(){return UUID.randomUUID()+"@example.com";}
 private String body(String email,String password)throws Exception{return mapper.writeValueAsString(Map.of("email",email,"password",password));}
 private org.springframework.test.web.servlet.ResultActions request(String path,String email,String password)throws Exception{
  return mvc.perform(post("/api/members"+path).contentType(MediaType.APPLICATION_JSON).content(body(email,password)));
 }
 @Test void registrationStoresBcryptNotPlaintext()throws Exception{
  String email=email();
  request("",email,PASSWORD).andExpect(status().isCreated()).andExpect(content().string(""));
  var stored=members.findByEmail(email).orElseThrow().getPasswordHash();
  assertNotEquals(PASSWORD,stored);assertTrue(new BCryptPasswordEncoder().matches(PASSWORD,stored));
 }
 @Test void canonicalEmailCannotRegisterTwice()throws Exception{
  String email=email();
  request(""," "+email.toUpperCase(Locale.ROOT)+" ",PASSWORD).andExpect(status().isCreated());
  request("",email,PASSWORD).andExpect(status().isConflict());
  assertTrue(members.findByEmail(email).isPresent());
 }
 @Test void correctPasswordAndNormalizedEmailAuthenticate()throws Exception{
  String email=email();request("",email,PASSWORD).andExpect(status().isCreated());
  request("/login",email.toUpperCase(Locale.ROOT),PASSWORD).andExpect(status().isNoContent()).andExpect(content().string(""));
 }
 @Test void incorrectAndMissingUserAreRejected()throws Exception{
  String email=email();request("",email,PASSWORD).andExpect(status().isCreated());
  request("/login",email,"incorrect-password").andExpect(status().isUnauthorized());
  request("/login",email(),"incorrect-password").andExpect(status().isUnauthorized());
 }
 @Test void invalidRegistrationDoesNotPersist()throws Exception{
  String email=email();
  request("",email,"short").andExpect(status().isBadRequest());
  request("",email,"가".repeat(25)).andExpect(status().isBadRequest());
  request("","not-an-email",PASSWORD).andExpect(status().isBadRequest());
  mvc.perform(post("/api/members").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isBadRequest());
  assertTrue(members.findByEmail(email).isEmpty());
 }
 @Test void simultaneousRegistrationHasExactlyOneWinner()throws Exception{
  String email=email();var ready=new CountDownLatch(2);var start=new CountDownLatch(1);
  try(var pool=Executors.newVirtualThreadPerTaskExecutor()){
   Callable<Integer> action=()->{ready.countDown();if(!start.await(5,TimeUnit.SECONDS))throw new IllegalStateException("start timeout");return request("",email,PASSWORD).andReturn().getResponse().getStatus();};
   var a=pool.submit(action);var b=pool.submit(action);
   try{assertTrue(ready.await(5,TimeUnit.SECONDS));}finally{start.countDown();}
   assertEquals(List.of(201,409),java.util.stream.Stream.of(a.get(20,TimeUnit.SECONDS),b.get(20,TimeUnit.SECONDS)).sorted().toList());
   assertTrue(members.findByEmail(email).isPresent());
  }
 }
}
