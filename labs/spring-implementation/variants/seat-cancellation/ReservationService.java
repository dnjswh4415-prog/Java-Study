package com.example.reservation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
public class ReservationService{
 private final ProductRepository products;private final ReservationRepository reservations;private final AuditProbe audit;
 public ReservationService(ProductRepository products,ReservationRepository reservations,AuditProbe audit){this.products=products;this.reservations=reservations;this.audit=audit;}
 @Transactional public ReservationView reserve(long productId,int quantity,String requestKey){
  if(productId<=0||quantity<=0||quantity>1000||requestKey==null||!requestKey.matches("[A-Za-z0-9_-]{1,64}"))throw new ReservationError(400,"INVALID_INPUT");
  var product=products.lockById(productId).orElseThrow(()->new ReservationError(404,"PRODUCT_MISSING"));
  var existing=reservations.findByProductIdAndRequestKey(productId,requestKey);
  if(existing.isPresent()){var r=existing.get();if(r.isCancelled())throw new ReservationError(409,"CANCELLED_KEY");if(r.getQuantity()!=quantity)throw new ReservationError(409,"KEY_CONFLICT");return ReservationView.from(r);}
  product.take(quantity);var r=reservations.saveAndFlush(new Reservation(productId,requestKey,quantity));audit.record();return ReservationView.from(r);
 }
 @Transactional public void cancel(long productId,String requestKey){
  if(productId<=0||requestKey==null||!requestKey.matches("[A-Za-z0-9_-]{1,64}"))throw new ReservationError(400,"INVALID_INPUT");
  var product=products.lockById(productId).orElseThrow(()->new ReservationError(404,"PRODUCT_MISSING"));
  var r=reservations.findByProductIdAndRequestKey(productId,requestKey).orElseThrow(()->new ReservationError(404,"RESERVATION_MISSING"));
  if(r.isCancelled())return;
  product.release(r.getQuantity());r.cancel();audit.record();
 }
}
