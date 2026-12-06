package com.example.reservation;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.stereotype.Component;
@Component public class AuditProbe{
 private final AtomicBoolean fail=new AtomicBoolean();
 public void failNext(){fail.set(true);}
 public void reset(){fail.set(false);}
 public void record(){if(fail.getAndSet(false))throw new IllegalStateException("simulated downstream failure");}
}
