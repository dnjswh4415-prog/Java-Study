package com.example.commerce;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.springframework.http.HttpStatus.*;
/** Full test cancellation only. Historical PAID order remains; refund state is separately recorded. */
@Service
public class PgRefundService{
 private final JdbcTemplate db;private final TransactionTemplate tx;private final TossTestGateway gateway;
 public PgRefundService(JdbcTemplate db,TransactionTemplate tx,TossTestGateway gateway){this.db=db;this.tx=tx;this.gateway=gateway;}
 private Intent locked(long member,long order){
  if(db.queryForList("SELECT id FROM lab_members WHERE id=? FOR UPDATE",Long.class,member).isEmpty())throw new ResponseStatusException(NOT_FOUND);
  if(db.queryForList("SELECT id FROM lab_orders WHERE id=? AND member_id=? FOR UPDATE",Long.class,order,member).isEmpty())throw new ResponseStatusException(NOT_FOUND);
  var rows=db.query("SELECT provider_order_id,payment_key,amount,state FROM lab_pg_intents WHERE order_id=?",(r,n)->new Intent(r.getString(1),r.getString(2),r.getLong(3),r.getString(4)),order);
  if(rows.isEmpty())throw new ResponseStatusException(NOT_FOUND);
  var i=rows.getFirst();if(!i.state().equals("DONE")||i.key()==null)throw new ResponseStatusException(CONFLICT,"승인된 테스트 결제만 취소할 수 있습니다.");return i;
 }
 private Refund existing(long order){
  var rows=db.query("SELECT state,reason FROM lab_pg_refunds WHERE order_id=?",(r,n)->new Refund(r.getString(1),r.getString(2)),order);return rows.isEmpty()?null:rows.getFirst();
 }
 private void enabled(){if(!gateway.enabled())throw new ResponseStatusException(SERVICE_UNAVAILABLE,"테스트 PG 설정 필요");}
 public Result state(long member,long order){return tx.execute(s->{var i=locked(member,order);var r=existing(order);return result(i,r==null?"NONE":r.state());});}
 public Result cancel(long member,long order,String reason){
  enabled();if(reason==null||reason.isBlank()||reason.length()>120)throw new ResponseStatusException(BAD_REQUEST);
  String clean=reason.strip();var request=tx.execute(s->{var i=locked(member,order);var r=existing(order);
   if(r==null){db.update("INSERT INTO lab_pg_refunds(order_id,state,reason) VALUES(?,'PENDING',?)",order,clean);r=new Refund("PENDING",clean);}
   if(!r.reason().equals(clean))throw new ResponseStatusException(CONFLICT,"이미 등록된 취소 이유와 다릅니다.");return new Request(i,r);
  });
  if(request.refund().state().equals("DONE"))return result(request.intent(),"DONE");
  var i=request.intent();return finish(member,order,i,gateway.cancel(i.key(),i.providerOrder(),clean));
 }
 public Result reconcile(long member,long order){
  enabled();var request=tx.execute(s->{var i=locked(member,order);var r=existing(order);if(r==null)throw new ResponseStatusException(CONFLICT,"취소 요청 기록 없음");return new Request(i,r);});
  if(request.refund().state().equals("DONE"))return result(request.intent(),"DONE");
  return finish(member,order,request.intent(),gateway.lookup(request.intent().key()));
 }
 private Result finish(long member,long order,Intent expected,TossTestGateway.Approval response){
  if(!expected.providerOrder().equals(response.orderId())||!expected.key().equals(response.paymentKey())||expected.amount()!=response.amount())throw new ResponseStatusException(BAD_GATEWAY,"취소 응답 불일치");
  // PARTIAL_CANCELED and all other statuses remain unresolved; only full CANCELED is accepted.
  if(!"CANCELED".equals(response.status()))return result(expected,"PENDING");
  return tx.execute(s->{var i=locked(member,order);if(!i.equals(expected)||existing(order)==null)throw new ResponseStatusException(CONFLICT);db.update("UPDATE lab_pg_refunds SET state='DONE' WHERE order_id=? AND state='PENDING'",order);return result(i,"DONE");});
 }
 private static Result result(Intent i,String state){return new Result(i.providerOrder(),i.amount(),state,"전액 테스트 취소 상태입니다. 승인 이력 PAID는 보존하며 출고/재고 복구는 별도 업무로 처리합니다.");}
 private record Intent(String providerOrder,String key,long amount,String state){}
 private record Refund(String state,String reason){}
 private record Request(Intent intent,Refund refund){}
 public record Result(String orderId,long amount,String refundState,String notice){}
}
