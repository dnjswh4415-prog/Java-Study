package com.example.springcourse;
import jakarta.persistence.*;
@Entity
@Table(name="course_items")
public class Item {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Version private Long version;
    @Column(nullable=false,length=100) private String name;
    @Column(nullable=false) private int quantity;
    protected Item(){}
    public Item(String name,int quantity){
        if(name==null||name.isBlank()||name.length()>100||quantity<0)throw new IllegalArgumentException("Invalid item");
        this.name=name;this.quantity=quantity;
    }
    public Long getId(){return id;}
    public String getName(){return name;}
    public int getQuantity(){return quantity;}
    void rename(String name){
        if(name==null||name.isBlank()||name.length()>100)throw new IllegalArgumentException("Invalid name");
        this.name=name;
    }
    void reserve(int amount){
        if(amount<=0)throw new IllegalArgumentException("Amount must be positive");
        if(amount>quantity)throw new StockConflict();
        quantity-=amount;
    }
}
class StockConflict extends RuntimeException {}
class ItemMissing extends RuntimeException {}
