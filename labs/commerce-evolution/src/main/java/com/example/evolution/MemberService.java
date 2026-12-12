package com.example.evolution;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.server.ResponseStatusException;
import java.util.Locale;
import java.nio.charset.StandardCharsets;
import static org.springframework.http.HttpStatus.*;
@Service
public class MemberService {
 private final MemberRepository repository;
 private final BCryptPasswordEncoder encoder=new BCryptPasswordEncoder();
 public MemberService(MemberRepository repository){this.repository=repository;}
 @Transactional public void register(String email,String password){
  String normalized=normalize(email);
  if(!validPassword(password))throw new ResponseStatusException(BAD_REQUEST);
  try{repository.saveAndFlush(new Member(normalized,encoder.encode(password)));}
  catch(DataIntegrityViolationException e){throw new ResponseStatusException(CONFLICT,"Email already registered");}
 }
 @Transactional(readOnly=true) public void login(String email,String password){
  String normalized=normalize(email);
  if(!validPassword(password)||repository.findByEmail(normalized).filter(m->encoder.matches(password,m.getPasswordHash())).isEmpty())throw new ResponseStatusException(UNAUTHORIZED,"Invalid credentials");
 }
 private static String normalize(String email){
  if(email==null)throw new ResponseStatusException(BAD_REQUEST);
  String value=email.strip().toLowerCase(Locale.ROOT);
  if(value.length()>254||!value.matches("[a-z0-9._%+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}"))throw new ResponseStatusException(BAD_REQUEST);
  return value;
 }
 private static boolean validPassword(String password){return password!=null&&password.length()>=12&&password.getBytes(StandardCharsets.UTF_8).length<=72&&!password.isBlank();}
}
