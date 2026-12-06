package com.example.reservation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface ReservationRepository extends JpaRepository<Reservation,Long>{
 Optional<Reservation> findByProductIdAndRequestKey(long productId,String requestKey);
}
