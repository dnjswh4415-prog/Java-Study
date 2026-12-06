package com.example.reservation;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
public interface ProductRepository extends JpaRepository<Product,Long>{
 @Lock(LockModeType.PESSIMISTIC_WRITE)
 @Query("select p from Product p where p.id=:id")
 Optional<Product> lockById(@Param("id") long id);
}
