package com.example.commerce;
import org.springframework.stereotype.Component;
public interface PaymentEvents {void afterPayment(long orderId);}
@Component class LocalPaymentEvents implements PaymentEvents{
 public void afterPayment(long orderId){/* Simulated payment only: no external provider or real money. */}
}
