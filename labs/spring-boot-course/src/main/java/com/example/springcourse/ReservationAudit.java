package com.example.springcourse;
import jakarta.persistence.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Component;
interface ReservationAudit {void record(long itemId,int amount);}
@Entity @Table(name="course_reservations")
class ReservationRecord {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false) private long itemId;
    @Column(nullable=false) private int amount;
    protected ReservationRecord(){}
    ReservationRecord(long itemId,int amount){this.itemId=itemId;this.amount=amount;}
}
interface ReservationRepository extends JpaRepository<ReservationRecord,Long>{}
@Component
class JpaReservationAudit implements ReservationAudit {
    private final ReservationRepository repository;
    JpaReservationAudit(ReservationRepository repository){this.repository=repository;}
    public void record(long itemId,int amount){repository.save(new ReservationRecord(itemId,amount));}
}
