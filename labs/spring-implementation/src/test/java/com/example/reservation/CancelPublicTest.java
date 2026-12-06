package com.example.reservation;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.util.*;
import java.util.concurrent.*;
import org.springframework.http.MediaType;
import com.fasterxml.jackson.databind.ObjectMapper;
@SpringBootTest @AutoConfigureMockMvc
class CancelPublicTest{
 static final String PATH="/api/seats/reservations";
 @Autowired MockMvc mvc;@Autowired ProductRepository products;@Autowired ReservationRepository reservations;@Autowired AuditProbe audit;@Autowired ObjectMapper mapper;
 @Autowired javax.sql.DataSource dataSource;
 @BeforeEach void reset()throws Exception{EngineVerification.require(dataSource);audit.reset();reservations.deleteAll();products.deleteAll();}
 long stock(int n){return products.save(new Product(n)).getId();}
 int remaining(long id){return products.findById(id).orElseThrow().getStock();}
 org.springframework.test.web.servlet.ResultActions claim(long id,int n,String key)throws Exception{return mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("productId",id,"quantity",n,"requestKey",key))));}
 List<Integer> race(java.util.concurrent.Callable<Integer> call)throws Exception{try(var pool=Executors.newFixedThreadPool(4)){var start=new CountDownLatch(1);var f=new ArrayList<Future<Integer>>();for(int i=0;i<4;i++)f.add(pool.submit(()->{start.await();return call.call();}));start.countDown();var result=new ArrayList<Integer>();for(var x:f)result.add(x.get(15,TimeUnit.SECONDS));return result;}}

 org.springframework.test.web.servlet.ResultActions cancel(long id,String key)throws Exception{return mvc.perform(delete(PATH+"/"+id+"/"+key));}
 @Test void bookingPersists()throws Exception{long id=stock(6);claim(id,2,"booking-1").andExpect(status().isCreated());assertEquals(4,remaining(id));}
 @Test void cancellationRestoresCapacity()throws Exception{long id=stock(6);claim(id,2,"booking-2").andExpect(status().isCreated());cancel(id,"booking-2").andExpect(status().isNoContent());assertEquals(6,remaining(id));assertTrue(reservations.findByProductIdAndRequestKey(id,"booking-2").orElseThrow().isCancelled());}
 @Test void unknownReservation()throws Exception{long id=stock(6);cancel(id,"missing").andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESERVATION_MISSING"));assertEquals(6,remaining(id));}
 @Test void invalidBooking()throws Exception{long id=stock(6);claim(id,-1,"bad").andExpect(status().isBadRequest());assertEquals(6,remaining(id));}
}
