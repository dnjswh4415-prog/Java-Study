package com.example.reservation;
import jakarta.persistence.*;
@Entity @Table(name="products")
public class Product {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false) private int stock;
 protected Product(){}
 public Product(int stock){if(stock<0)throw new IllegalArgumentException();this.stock=stock;}
 public void release(int amount){if(amount<=0)throw new IllegalArgumentException();stock=Math.addExact(stock,amount);}
 public Long getId(){return id;}public int getStock(){return stock;}
 public void take(int amount){if(amount<=0)throw new ReservationError(400,"INVALID_INPUT");if(amount>stock)throw new ReservationError(409,"STOCK_CONFLICT");stock-=amount;}
}
