package com.example.springcourse;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import static org.springframework.security.config.Customizer.withDefaults;
@Configuration
class LabSecurity {
    @Bean SecurityFilterChain chain(HttpSecurity http)throws Exception{
        return http.authorizeHttpRequests(auth->auth
                .requestMatchers(HttpMethod.GET,"/api/items","/api/items/**").permitAll()
                .requestMatchers(HttpMethod.POST,"/api/items","/api/items/**").hasRole("ADMIN")
                .anyRequest().denyAll()).httpBasic(withDefaults()).build(); // CSRF remains enabled
    }
    @Bean UserDetailsService users(LabSettings settings){
        var encoder=new BCryptPasswordEncoder();
        String encoded=encoder.encode(settings.demoPassword());
        return new InMemoryUserDetailsManager(
                User.withUsername("learner").password(encoded).roles("USER").build(),
                User.withUsername("admin").password(encoded).roles("ADMIN").build());
    }
    @Bean BCryptPasswordEncoder passwordEncoder(){return new BCryptPasswordEncoder();}
}
