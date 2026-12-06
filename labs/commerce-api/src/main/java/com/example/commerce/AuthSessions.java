package com.example.commerce;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Instant;
import java.util.*;
@Service
public class AuthSessions {
 private final JdbcTemplate db;private final JwtEncoder encoder;private final TransactionTemplate tx;
 private final SecureRandom random=new SecureRandom();
 public AuthSessions(JdbcTemplate db,JwtEncoder encoder,TransactionTemplate tx){this.db=db;this.encoder=encoder;this.tx=new TransactionTemplate(Objects.requireNonNull(tx.getTransactionManager()));this.tx.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED);}
 private String opaque(){byte[] bytes=new byte[32];random.nextBytes(bytes);return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);}
 static String hash(String token){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
 public CommerceController.Token start(long member,String role){
  String sid=UUID.randomUUID().toString(),refresh=opaque();long expires=Instant.now().getEpochSecond()+7*86400;
  db.update("INSERT INTO lab_auth_sessions(sid,member_id,refresh_hash,generation,expires_at,revoked) VALUES(?,?,?,0,?,FALSE)",sid,member,hash(refresh),expires);
  return token(member,role,sid,0,refresh);
 }
 private CommerceController.Token token(long member,String role,String sid,int generation,String refresh){return new CommerceController.Token(LabSecurity.issue(encoder,member,role,sid,generation),900,refresh);}
 public CommerceController.Token refresh(String raw){
  if(raw==null||!raw.matches("[A-Za-z0-9_-]{43}"))throw denied();
  String digest=hash(raw);
  // Return null rather than throwing inside transaction so reuse-triggered revocation commits.
  var result=tx.execute(status->{
   var rows=db.query("SELECT sid,member_id,generation,expires_at,revoked FROM lab_auth_sessions WHERE refresh_hash=? FOR UPDATE",(rs,n)->new Row(rs.getString(1),rs.getLong(2),rs.getInt(3),rs.getLong(4),rs.getBoolean(5)),digest);
   if(rows.isEmpty()){
    var previous=db.queryForList("SELECT sid FROM lab_consumed_refresh WHERE refresh_hash=?",String.class,digest);
    if(!previous.isEmpty())db.update("UPDATE lab_auth_sessions SET revoked=TRUE WHERE sid=?",previous.getFirst());
    return null;
   }
   var r=rows.getFirst();
   if(r.revoked()||r.expires()<=Instant.now().getEpochSecond())return null;
   String role=db.queryForObject("SELECT role FROM lab_members WHERE id=?",String.class,r.member());
   String next=opaque();db.update("INSERT INTO lab_consumed_refresh(refresh_hash,sid) VALUES(?,?)",digest,r.sid());
   db.update("UPDATE lab_auth_sessions SET refresh_hash=?,generation=generation+1 WHERE sid=?",hash(next),r.sid());
   return token(r.member(),role,r.sid(),r.generation()+1,next);
  });
  if(result==null)throw denied();return result;
 }
 public void revoke(Jwt jwt){db.update("UPDATE lab_auth_sessions SET revoked=TRUE WHERE sid=? AND member_id=?",jwt.getClaimAsString("sid"),Long.parseLong(jwt.getSubject()));}
 public boolean active(Jwt jwt){
  try{
   String sid=jwt.getClaimAsString("sid");Number generation=jwt.getClaim("generation");
   if(sid==null||generation==null)return false;
   var roles=jwt.getClaimAsStringList("roles");
   return db.queryForObject("SELECT COUNT(*) FROM lab_auth_sessions s JOIN lab_members m ON m.id=s.member_id WHERE s.sid=? AND s.member_id=? AND s.generation=? AND s.revoked=FALSE AND s.expires_at>? AND m.role=?",Integer.class,sid,Long.parseLong(jwt.getSubject()),generation.intValue(),Instant.now().getEpochSecond(),roles==null||roles.size()!=1?"":roles.getFirst())==1;
  }catch(RuntimeException ex){return false;}
 }
 private static ResponseStatusException denied(){return new ResponseStatusException(UNAUTHORIZED,"갱신 토큰을 사용할 수 없습니다.");}
 private record Row(String sid,long member,int generation,long expires,boolean revoked){}
}
