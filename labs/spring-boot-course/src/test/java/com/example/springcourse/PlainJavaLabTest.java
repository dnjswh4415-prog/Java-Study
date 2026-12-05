package com.example.springcourse;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PlainJavaLabTest {
    interface Gateway {String pay();}
    static class OrderService {
        private final Gateway gateway;
        OrderService(Gateway gateway){this.gateway=gateway;}
        String order(){return gateway.pay();}
    }
    @Test void plainConstructorInjectionNeedsNoSpring(){
        assertEquals("OK",new OrderService(()->"OK").order());
        assertThrows(IllegalStateException.class,()->new OrderService(()->{throw new IllegalStateException("failure");}).order());
    }
}
