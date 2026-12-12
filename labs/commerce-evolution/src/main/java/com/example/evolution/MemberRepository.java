package com.example.evolution;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
public interface MemberRepository extends JpaRepository<Member,Long>{
 Optional<Member> findByEmail(String email);
 @Lock(LockModeType.PESSIMISTIC_WRITE)
 @Query("select m from Member m where m.email=:email")
 Optional<Member> lockByEmail(@Param("email") String email);
}
