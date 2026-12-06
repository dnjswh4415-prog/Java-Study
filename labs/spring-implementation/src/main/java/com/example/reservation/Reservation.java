package com.example.reservation;
import jakarta.persistence.*;
@Entity @Table(name="reservations",uniqueConstraints=@UniqueConstraint(columnNames={"product_id","request_key"}))
public class Reservation {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(name="product_id",nullable=false) private long productId;
 @Column(name="request_key",nullable=false,length=64) private String requestKey;
 @Column(nullable=false) private int quantity;
 @Column(nullable=false) private boolean cancelled;
 public boolean isCancelled(){return cancelled;}public void cancel(){cancelled=true;}
 protected Reservation(){}
 public Reservation(long productId,String requestKey,int quantity){this.productId=productId;this.requestKey=requestKey;this.quantity=quantity;}
 public Long getId(){return id;}public long getProductId(){return productId;}public String getRequestKey(){return requestKey;}public int getQuantity(){return quantity;}
}
