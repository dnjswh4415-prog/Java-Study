package com.example.commerce;
import static com.example.commerce.CommerceController.*;
import static org.springframework.http.HttpStatus.*;
import org.springframework.jdbc.core.*;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.web.server.ResponseStatusException;
import java.sql.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
@Service
public class CommerceService {
 private final JdbcTemplate db;
 private final PasswordEncoder passwords;
 private final AuthSessions sessions;
 private final PaymentEvents events;
 private final TossTestGateway pg;
 private final String dummyHash;
 public CommerceService(JdbcTemplate db,PasswordEncoder passwords,AuthSessions sessions,PaymentEvents events,TossTestGateway pg){this.db=db;this.passwords=passwords;this.sessions=sessions;this.events=events;this.pg=pg;dummyHash=passwords.encode("not-an-account-password");}
 private long insert(String sql,Object... args){
  var key=new GeneratedKeyHolder();
  db.update(c->{var s=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS);for(int i=0;i<args.length;i++)s.setObject(i+1,args[i]);return s;},key);
  return Objects.requireNonNull(key.getKey()).longValue();
 }
 private static <T>T first(List<T> rows){if(rows.isEmpty())throw new ResponseStatusException(NOT_FOUND);return rows.getFirst();}
 private static ResponseStatusException conflict(String message){return new ResponseStatusException(CONFLICT,message);}
 @Transactional public Member register(Register r){
  if(r.username().equals("lab_admin"))throw conflict("예약된 ID");
  if(r.password().getBytes(StandardCharsets.UTF_8).length>72)throw new ResponseStatusException(BAD_REQUEST,"비밀번호 바이트 제한");
  try{return member(insert("INSERT INTO lab_members(username,password_hash,display_name,role) VALUES(?,?,?,'USER')",r.username(),passwords.encode(r.password()),r.displayName().strip()));}
  catch(DuplicateKeyException e){throw conflict("이미 사용 중인 ID");}
 }
 public Token login(Login r){
  var rows=db.query("SELECT id,password_hash,role FROM lab_members WHERE username=?",(rs,n)->new Credential(rs.getLong(1),rs.getString(2),rs.getString(3)),r.username());
  if(r.password().getBytes(StandardCharsets.UTF_8).length>72)throw new ResponseStatusException(UNAUTHORIZED);
  boolean valid=passwords.matches(r.password(),rows.isEmpty()?dummyHash:rows.getFirst().hash());
  if(rows.isEmpty()||!valid)throw new ResponseStatusException(UNAUTHORIZED);
  var c=rows.getFirst();return sessions.start(c.id(),c.role());
 }
 private record Credential(long id,String hash,String role){}
 public Member member(long id){return first(db.query("SELECT id,username,display_name,role FROM lab_members WHERE id=?",(rs,n)->new Member(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4)),id));}
 @Transactional public Member profile(long id,String name){if(db.update("UPDATE lab_members SET display_name=? WHERE id=?",name.strip(),id)!=1)throw new ResponseStatusException(NOT_FOUND);return member(id);}
 private static final RowMapper<Product> PRODUCTS=(r,n)->new Product(r.getLong("id"),r.getString("sku"),r.getString("name"),r.getLong("price"),r.getInt("stock"),r.getBoolean("active"));
 private Product product(long id,boolean lock){return first(db.query("SELECT * FROM lab_products WHERE id=?"+(lock?" FOR UPDATE":""),PRODUCTS,id));}
 @Transactional public Product create(CreateProduct r){
  try{return product(insert("INSERT INTO lab_products(sku,name,price,stock,active) VALUES(?,?,?,?,TRUE)",r.sku(),r.name().strip(),r.price(),r.stock()),false);}
  catch(DuplicateKeyException e){throw conflict("중복 SKU");}
 }
 @Transactional public Product update(long id,UpdateProduct r){product(id,true);db.update("UPDATE lab_products SET name=?,price=? WHERE id=?",r.name().strip(),r.price(),id);return product(id,false);}
 @Transactional public Product deactivate(long id){product(id,true);db.update("UPDATE lab_products SET active=FALSE WHERE id=?",id);return product(id,false);}
 public List<Product> products(int page,int size){if(page<0||page>10000||size<1||size>50)throw new ResponseStatusException(BAD_REQUEST);return db.query("SELECT * FROM lab_products WHERE active=TRUE ORDER BY id LIMIT ? OFFSET ?",PRODUCTS,size,(long)page*size);}
 private void lockMember(long id){first(db.queryForList("SELECT id FROM lab_members WHERE id=? FOR UPDATE",Long.class,id));}
 private static final RowMapper<Order> ORDERS=(r,n)->new Order(r.getLong("id"),r.getLong("member_id"),r.getLong("product_id"),r.getInt("quantity"),r.getLong("unit_price"),Math.multiplyExact(r.getLong("unit_price"),r.getInt("quantity")),r.getString("status"));
 public Order getOrder(long member,long id){return first(db.query("SELECT * FROM lab_orders WHERE member_id=? AND id=?",ORDERS,member,id));}
 // Member lock serializes that member's keys. Non-locking lookup under READ COMMITTED
 // avoids taking a missing-key next-key/gap lock before acquiring the product row.
 @Transactional(isolation=Isolation.READ_COMMITTED) public Order order(long member,CreateOrder r){
  lockMember(member);
  var prior=db.query("SELECT * FROM lab_orders WHERE member_id=? AND request_key=?",ORDERS,member,r.requestKey());
  if(!prior.isEmpty()){var o=prior.getFirst();if(o.productId()!=r.productId()||o.quantity()!=r.quantity())throw conflict("같은 요청 키의 다른 내용");return o;}
  var p=product(r.productId(),true);
  if(!p.active())throw conflict("판매 종료");
  if(db.update("UPDATE lab_products SET stock=stock-? WHERE id=? AND stock>=? AND active=TRUE",r.quantity(),p.id(),r.quantity())!=1)throw conflict("재고 부족");
  long id=insert("INSERT INTO lab_orders(member_id,product_id,request_key,quantity,unit_price,status) VALUES(?,?,?,?,?,'PENDING')",member,p.id(),r.requestKey(),r.quantity(),p.price());
  return getOrder(member,id);
 }
 private static final RowMapper<Payment> PAYMENTS=(r,n)->new Payment(r.getLong("id"),r.getLong("order_id"),r.getLong("amount"),"PAID");
 @Transactional(isolation=Isolation.READ_COMMITTED) public Payment pay(long member,long orderId,Pay r){
  lockMember(member);
  var o=first(db.query("SELECT * FROM lab_orders WHERE member_id=? AND id=? FOR UPDATE",ORDERS,member,orderId));
  if(pg.enabled()||db.queryForObject("SELECT COUNT(*) FROM lab_pg_intents WHERE order_id=?",Integer.class,orderId)>0)throw conflict("PG 주문은 모의 결제로 완료할 수 없습니다.");
  if(o.total()!=r.amount())throw conflict("결제 금액 불일치");
  var prior=db.query("SELECT * FROM lab_payments WHERE member_id=? AND request_key=?",PAYMENTS,member,r.requestKey());
  if(!prior.isEmpty()){var p=prior.getFirst();if(p.orderId()!=orderId||p.amount()!=r.amount())throw conflict("결제 키 재사용");return p;}
  if(!o.status().equals("PENDING"))throw conflict("이미 결제된 주문");
  long id=insert("INSERT INTO lab_payments(order_id,member_id,request_key,amount) VALUES(?,?,?,?)",orderId,member,r.requestKey(),r.amount());
  if(db.update("UPDATE lab_orders SET status='PAID' WHERE id=? AND status='PENDING'",orderId)!=1)throw conflict("주문 상태 변경");
  events.afterPayment(orderId);
  return new Payment(id,orderId,r.amount(),"PAID");
 }
}
