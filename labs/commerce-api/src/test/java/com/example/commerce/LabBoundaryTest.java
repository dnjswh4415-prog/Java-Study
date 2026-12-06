package com.example.commerce;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;
class LabBoundaryTest{
 @Test void rateLimitAndMinuteReset(){
  var now=new java.util.concurrent.atomic.AtomicLong(120_000);
  Clock c=new Clock(){public ZoneId getZone(){return ZoneOffset.UTC;}public Clock withZone(ZoneId z){return this;}public Instant instant(){return Instant.ofEpochMilli(now.get());}};
  var f=new LabBoundaryFilter(c);
  for(int i=0;i<30;i++)assertTrue(f.allow("/api/auth/register"));
  assertFalse(f.allow("/api/auth/register"));assertTrue(f.allow("/api/auth/login"));
  now.addAndGet(60_000);assertTrue(f.allow("/api/auth/register"));
 }
 @Test void rejectsNonLoopbackAndOversizeDeclaredBody()throws Exception{
  var f=new LabBoundaryFilter(Clock.systemUTC());
  var r=new MockHttpServletRequest("POST","/api/auth/login");r.setRemoteAddr("203.0.113.5");r.addHeader("X-Forwarded-For","127.0.0.1");
  var resp=new MockHttpServletResponse();f.doFilter(r,resp,(a,b)->fail("non-loopback reached app"));assertEquals(403,resp.getStatus());
  r=new MockHttpServletRequest("POST","/api/auth/login");r.setRemoteAddr("127.0.0.1");r.setContent(new byte[16_385]);resp=new MockHttpServletResponse();
  f.doFilter(r,resp,(a,b)->fail("oversize reached app"));assertEquals(413,resp.getStatus());
 }
}
