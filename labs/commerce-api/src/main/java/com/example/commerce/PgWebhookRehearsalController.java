package com.example.commerce;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;
/** Admin-only local webhook rehearsal. Event body is a hint, not authenticated provider proof. */
@RestController
@RequestMapping("/api/admin/pg-webhook-rehearsal")
public class PgWebhookRehearsalController{
 private final JdbcTemplate db;private final PgPaymentService payments;private final PgRefundService refunds;
 public PgWebhookRehearsalController(JdbcTemplate db,PgPaymentService payments,PgRefundService refunds){this.db=db;this.payments=payments;this.refunds=refunds;}
 @PostMapping public Object replay(@Valid @RequestBody Event e){
  var rows=db.query("SELECT p.order_id,o.member_id,p.state FROM lab_pg_intents p JOIN lab_orders o ON o.id=p.order_id WHERE p.payment_key=? AND p.provider_order_id=?",(r,n)->new Known(r.getLong(1),r.getLong(2),r.getString(3)),e.paymentKey(),e.orderId());
  if(rows.isEmpty())throw new ResponseStatusException(NOT_FOUND,"미등록 결제");
  var k=rows.getFirst();
  if(k.state().equals("DONE")&&db.queryForObject("SELECT COUNT(*) FROM lab_pg_refunds WHERE order_id=?",Integer.class,k.order())>0)return refunds.reconcile(k.member(),k.order());
  return payments.reconcile(k.member(),k.order());
 }
 private record Known(long order,long member,String state){}
 public record Event(@NotBlank @Pattern(regexp="study-[a-f0-9-]{36}") String orderId,@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{1,200}") String paymentKey){}
}
