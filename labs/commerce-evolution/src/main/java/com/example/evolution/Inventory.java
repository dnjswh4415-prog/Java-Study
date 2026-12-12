package com.example.evolution;
import jakarta.persistence.*;
@Entity @Table(name="evolution_inventory")
public class Inventory {
 @Id @Column(name="product_id") private Long productId;
 @Column(nullable=false) private int stock;
 protected Inventory(){}
 public Inventory(long productId,int stock){if(stock<0)throw new IllegalArgumentException();this.productId=productId;this.stock=stock;}
 public int getStock(){return stock;}
 public void deduct(int quantity){if(quantity<1||quantity>stock)throw new IllegalArgumentException();stock-=quantity;}
}
