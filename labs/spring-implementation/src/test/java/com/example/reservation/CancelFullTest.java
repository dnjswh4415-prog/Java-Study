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
class CancelFullTest{
 static final String PATH="/api/seats/reservations";
 @Autowired MockMvc mvc;@Autowired ProductRepository products;@Autowired ReservationRepository reservations;@Autowired AuditProbe audit;@Autowired ObjectMapper mapper;
 @Autowired javax.sql.DataSource dataSource;
 @BeforeEach void reset()throws Exception{EngineVerification.require(dataSource);audit.reset();reservations.deleteAll();products.deleteAll();}
 long stock(int n){return products.save(new Product(n)).getId();}
 int remaining(long id){return products.findById(id).orElseThrow().getStock();}
 org.springframework.test.web.servlet.ResultActions claim(long id,int n,String key)throws Exception{return mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("productId",id,"quantity",n,"requestKey",key))));}
 List<Integer> race(java.util.concurrent.Callable<Integer> call)throws Exception{try(var pool=Executors.newFixedThreadPool(4)){var start=new CountDownLatch(1);var f=new ArrayList<Future<Integer>>();for(int i=0;i<4;i++)f.add(pool.submit(()->{start.await();return call.call();}));start.countDown();var result=new ArrayList<Integer>();for(var x:f)result.add(x.get(15,TimeUnit.SECONDS));return result;}}

 org.springframework.test.web.servlet.ResultActions cancel(long id,String key)throws Exception{return mvc.perform(delete(PATH+"/"+id+"/"+key));}
 @Test void cancellationReplayDoesNotRestoreTwice()throws Exception{long id=stock(9);claim(id,3,"repeat").andExpect(status().isCreated());cancel(id,"repeat").andExpect(status().isNoContent());cancel(id,"repeat").andExpect(status().isNoContent());assertEquals(9,remaining(id));assertEquals(1,reservations.count());}
 @Test void cancelledKeyCannotReopen()throws Exception{long id=stock(9);claim(id,3,"old").andExpect(status().isCreated());cancel(id,"old").andExpect(status().isNoContent());claim(id,3,"old").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CANCELLED_KEY"));assertEquals(9,remaining(id));claim(id,3,"new").andExpect(status().isCreated());assertEquals(6,remaining(id));}
 @Test void differentProductDoesNotCancel()throws Exception{long a=stock(9),b=stock(9);claim(a,3,"key").andExpect(status().isCreated());cancel(b,"key").andExpect(status().isNotFound());assertEquals(6,remaining(a));assertEquals(9,remaining(b));}
 @Test void auditFailureRollsBackCancellation()throws Exception{long id=stock(9);claim(id,3,"rollback").andExpect(status().isCreated());audit.failNext();assertThrows(Exception.class,()->cancel(id,"rollback"));assertEquals(6,remaining(id));assertFalse(reservations.findByProductIdAndRequestKey(id,"rollback").orElseThrow().isCancelled());cancel(id,"rollback").andExpect(status().isNoContent());assertEquals(9,remaining(id));}
 @Test void concurrentCancelsRestoreExactlyOnce()throws Exception{long id=stock(9);claim(id,4,"race").andExpect(status().isCreated());assertEquals(List.of(204,204,204,204),race(()->cancel(id,"race").andReturn().getResponse().getStatus()));assertEquals(9,remaining(id));assertTrue(reservations.findByProductIdAndRequestKey(id,"race").orElseThrow().isCancelled());}
 @Test void concurrentDuplicateBookingsApplyOnce()throws Exception{long id=stock(9);assertEquals(List.of(201,201,201,201),race(()->claim(id,2,"same").andReturn().getResponse().getStatus()));assertEquals(7,remaining(id));assertEquals(1,reservations.count());}
}
