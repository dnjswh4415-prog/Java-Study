package com.example.evolution;
import jakarta.persistence.*;
import java.util.*;
@Entity @Table(name="evolution_orders",uniqueConstraints=@UniqueConstraint(name="uq_order_member_key",columnNames={"member_id","request_key"}))
public class PurchaseOrder {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="member_id",nullable=false) private Member member;
 @Column(nullable=false) private long total;
 @Column(name="request_key",length=64) private String requestKey;
 @OneToMany(mappedBy="order",cascade=CascadeType.ALL,orphanRemoval=true) @OrderBy("id ASC") private List<PurchaseLine> lines=new ArrayList<>();
 protected PurchaseOrder(){}
 public PurchaseOrder(Member member){this(member,null);}
 public PurchaseOrder(Member member,String requestKey){this.member=member;this.requestKey=requestKey;}
 public void add(Product product,int quantity){
  long price=product.getPrice();total=Math.addExact(total,Math.multiplyExact(price,quantity));
  lines.add(new PurchaseLine(this,product,quantity,price));
 }
 public Long getId(){return id;} public long getTotal(){return total;}
 public List<PurchaseLine> getLines(){return Collections.unmodifiableList(lines);}
}
