package com.example.evolution;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder,Long>{
 Optional<PurchaseOrder> findByIdAndMember_Email(Long id,String email);
 Optional<PurchaseOrder> findByMember_EmailAndRequestKey(String email,String requestKey);
}
