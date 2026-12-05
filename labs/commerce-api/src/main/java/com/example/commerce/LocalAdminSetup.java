package com.example.commerce;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.nio.charset.StandardCharsets;
@Configuration
class LocalAdminSetup {
 @Bean ApplicationRunner localAdmin(JdbcTemplate db,PasswordEncoder encoder,@Value("${LAB_ADMIN_PASSWORD:}") String password){
  return args->{if(password.isBlank())return;if(password.length()<12||password.getBytes(StandardCharsets.UTF_8).length>72)throw new IllegalArgumentException("LAB_ADMIN_PASSWORD must be 12+ characters, <=72 UTF-8 bytes");
   var roles=db.queryForList("SELECT role FROM lab_members WHERE username='lab_admin'",String.class);
   if(roles.isEmpty())db.update("INSERT INTO lab_members(username,password_hash,display_name,role) VALUES('lab_admin',?,'Lab administrator','ADMIN')",encoder.encode(password));
   else if(!roles.getFirst().equals("ADMIN"))throw new IllegalStateException("lab_admin username already reserved by another account");
  };
 }
}
