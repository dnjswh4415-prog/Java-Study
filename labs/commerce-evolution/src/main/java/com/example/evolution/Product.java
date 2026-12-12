package com.example.evolution;
import jakarta.persistence.*;
@Entity @Table(name="evolution_products")
public class Product {
 @Id private Long id;
 @Column(nullable=false,length=100) private String name;
 @Column(nullable=false) private long price;
 @Column(nullable=false) private boolean active;
 protected Product(){}
 public Product(long id,String name,long price,boolean active){this.id=id;this.name=name;this.price=price;this.active=active;}
 public Long getId(){return id;} public String getName(){return name;} public long getPrice(){return price;}
}
