package com.example.reservation;
public record ReservationView(long id,long productId,int quantity,String requestKey){
 public static ReservationView from(Reservation r){return new ReservationView(r.getId(),r.getProductId(),r.getQuantity(),r.getRequestKey());}
}
