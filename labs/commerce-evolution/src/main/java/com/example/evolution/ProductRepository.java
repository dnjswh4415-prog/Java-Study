package com.example.evolution;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;
import java.util.*;
public interface ProductRepository extends JpaRepository<Product,Long> {
 List<Product> findByActiveTrueOrderByIdAsc(Pageable page);
 Optional<Product> findByIdAndActiveTrue(Long id);
}
