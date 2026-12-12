package com.example.evolution;
import jakarta.persistence.*;
@Entity @Table(name="evolution_order_lines")
public class PurchaseLine {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="order_id",nullable=false) private PurchaseOrder order;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="product_id",nullable=false) private Product product;
 @Column(nullable=false) private int quantity;
 @Column(name="unit_price",nullable=false) private long unitPrice;
 protected PurchaseLine(){}
 public PurchaseLine(PurchaseOrder order,Product product,int quantity,long unitPrice){this.order=order;this.product=product;this.quantity=quantity;this.unitPrice=unitPrice;}
 public long getProductId(){return product.getId();} public int getQuantity(){return quantity;} public long getUnitPrice(){return unitPrice;}
}
