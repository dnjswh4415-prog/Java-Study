package com.example.evolution;
import jakarta.persistence.*;
@Entity @Table(name="evolution_members",uniqueConstraints=@UniqueConstraint(columnNames="email"))
public class Member {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false,length=254) private String email;
 @Column(nullable=false,length=100) private String passwordHash;
 protected Member(){}
 public Member(String email,String passwordHash){this.email=email;this.passwordHash=passwordHash;}
 public String getPasswordHash(){return passwordHash;}
}
