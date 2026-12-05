package com.example.commerce;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.springframework.http.HttpStatus.*;
@Service
public class PgPaymentService {
 private final JdbcTemplate db;private final TransactionTemplate tx;private final TossTestGateway gateway;private final CommerceService commerce;
 public PgPaymentService(JdbcTemplate db,TransactionTemplate tx,TossTestGateway gateway,CommerceService commerce){this.db=db;this.tx=tx;this.gateway=gateway;this.commerce=commerce;}
 private void enabled(){if(!gateway.enabled())throw new ResponseStatusException(SERVICE_UNAVAILABLE,"PG 테스트 환경 미설정");}
 private void lock(long member,long order){
  if(db.queryForList("SELECT id FROM lab_members WHERE id=? FOR UPDATE",Long.class,member).isEmpty())throw new ResponseStatusException(NOT_FOUND);
  if(db.queryForList("SELECT id FROM lab_orders WHERE id=? AND member_id=? FOR UPDATE",Long.class,order,member).isEmpty())throw new ResponseStatusException(NOT_FOUND);
 }
 private Intent read(long order){
  var rows=db.query("SELECT provider_order_id,payment_key,amount,state FROM lab_pg_intents WHERE order_id=?",(r,n)->new Intent(r.getString(1),r.getString(2),r.getLong(3),r.getString(4)),order);
  if(rows.isEmpty())throw new ResponseStatusException(NOT_FOUND,"결제 준비 필요");return rows.getFirst();
 }
 public Prepared prepare(long member,long order){
  enabled();
  return tx.execute(status->{lock(member,order);var o=commerce.getOrder(member,order);
   if(!o.status().equals("PENDING"))throw new ResponseStatusException(CONFLICT,"이미 완료된 주문");
   if(db.queryForObject("SELECT COUNT(*) FROM lab_pg_intents WHERE order_id=?",Integer.class,order)==0)
    db.update("INSERT INTO lab_pg_intents(order_id,provider_order_id,amount,state) VALUES(?,?,?,'PREPARED')",order,"study-"+UUID.randomUUID(),o.total());
   var i=read(order);return new Prepared(i.providerOrder(),i.amount(),i.state());
  });
 }
 private Intent claim(long member,long order,String paymentKey,String providerOrder,long amount){
  return tx.execute(status->{lock(member,order);var i=read(order);
   if(!i.providerOrder().equals(providerOrder)||i.amount()!=amount)throw new ResponseStatusException(CONFLICT,"서버 주문 정보 불일치");
   if(i.paymentKey()!=null&&!i.paymentKey().equals(paymentKey))throw new ResponseStatusException(CONFLICT,"다른 결제 식별자");
   if(i.state().equals("DONE"))return i;
   if(i.paymentKey()==null)try{db.update("UPDATE lab_pg_intents SET payment_key=?,state='PENDING' WHERE order_id=?",paymentKey,order);}
   catch(org.springframework.dao.DuplicateKeyException e){throw new ResponseStatusException(CONFLICT,"이미 연결된 결제 식별자");}
   return read(order);
  });
 }
 public Prepared confirm(long member,long order,String providerOrder,String key,long amount){
  enabled();var i=claim(member,order,key,providerOrder,amount);if(i.state().equals("DONE"))return prepared(i);
  // No database lock or transaction spans the remote call. Persist the intent before the call.
  var approval=gateway.confirm(i.providerOrder(),i.paymentKey(),i.amount());return finish(member,order,i,approval);
 }
 public Prepared reconcile(long member,long order){
  enabled();var i=tx.execute(s->{lock(member,order);return read(order);});
  if(i.state().equals("DONE"))return prepared(i);
  if(i.paymentKey()==null)throw new ResponseStatusException(CONFLICT,"아직 승인 요청 전");
  return finish(member,order,i,gateway.lookup(i.paymentKey()));
 }
 private Prepared finish(long member,long order,Intent expected,TossTestGateway.Approval a){
  if(!expected.providerOrder().equals(a.orderId())||!expected.paymentKey().equals(a.paymentKey())||expected.amount()!=a.amount())throw new ResponseStatusException(BAD_GATEWAY,"PG 응답 식별자·금액 불일치");
  if(!a.status().equals("DONE"))return new Prepared(expected.providerOrder(),expected.amount(),"PENDING");
  return tx.execute(s->{lock(member,order);var i=read(order);if(i.state().equals("DONE"))return prepared(i);
   if(!i.providerOrder().equals(expected.providerOrder())||!Objects.equals(i.paymentKey(),expected.paymentKey())||i.amount()!=expected.amount())throw new ResponseStatusException(CONFLICT);
   if(db.update("UPDATE lab_orders SET status='PAID' WHERE id=? AND member_id=? AND status='PENDING'",order,member)!=1)throw new ResponseStatusException(CONFLICT,"주문 상태 불일치");
   db.update("INSERT INTO lab_payments(order_id,member_id,request_key,amount) VALUES(?,?,?,?)",order,member,"pg-"+i.providerOrder(),i.amount());
   db.update("UPDATE lab_pg_intents SET state='DONE' WHERE order_id=?",order);return new Prepared(i.providerOrder(),i.amount(),"DONE");
  });
 }
 private static Prepared prepared(Intent i){return new Prepared(i.providerOrder(),i.amount(),i.state());}
 private record Intent(String providerOrder,String paymentKey,long amount,String state){}
 public record Prepared(String orderId,long amount,String state){}
}
