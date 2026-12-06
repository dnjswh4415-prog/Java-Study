package com.example.reservation;
public class ReservationError extends RuntimeException{
 private final int status;
 public ReservationError(int status,String code){super(code);this.status=status;}
 public int status(){return status;}
}
