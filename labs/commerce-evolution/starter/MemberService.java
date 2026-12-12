package com.example.evolution;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.NOT_IMPLEMENTED;
@Service
public class MemberService {
 private final MemberRepository repository;
 public MemberService(MemberRepository repository){this.repository=repository;}
 public void register(String email,String password){throw new ResponseStatusException(NOT_IMPLEMENTED,"TODO V2");}
 public void login(String email,String password){throw new ResponseStatusException(NOT_IMPLEMENTED,"TODO V2");}
}
