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
class CouponPublicTest{
 static final String PATH="/api/coupons/claims";
 @Autowired MockMvc mvc;@Autowired ProductRepository products;@Autowired ReservationRepository reservations;@Autowired AuditProbe audit;@Autowired ObjectMapper mapper;
 @Autowired javax.sql.DataSource dataSource;
 @BeforeEach void reset()throws Exception{EngineVerification.require(dataSource);audit.reset();reservations.deleteAll();products.deleteAll();}
 long stock(int n){return products.save(new Product(n)).getId();}
 int remaining(long id){return products.findById(id).orElseThrow().getStock();}
 org.springframework.test.web.servlet.ResultActions claim(long id,int n,String key)throws Exception{return mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("productId",id,"quantity",n,"requestKey",key))));}
 List<Integer> race(java.util.concurrent.Callable<Integer> call)throws Exception{try(var pool=Executors.newFixedThreadPool(4)){var start=new CountDownLatch(1);var f=new ArrayList<Future<Integer>>();for(int i=0;i<4;i++)f.add(pool.submit(()->{start.await();return call.call();}));start.countDown();var result=new ArrayList<Integer>();for(var x:f)result.add(x.get(15,TimeUnit.SECONDS));return result;}}

 @Test void issueOne(){long id=stock(4);try{claim(id,1,"customer-17").andExpect(status().isCreated()).andExpect(jsonPath("$.quantity").value(1));}catch(Exception e){throw new RuntimeException(e);}assertEquals(3,remaining(id));assertEquals(1,reservations.count());}
 @Test void rejectsMultiQuantity()throws Exception{long id=stock(4);claim(id,2,"customer-5").andExpect(status().isBadRequest());assertEquals(4,remaining(id));assertEquals(0,reservations.count());}
 @Test void rejectsInvalidCustomer()throws Exception{long id=stock(4);claim(id,1,"anonymous").andExpect(status().isBadRequest());assertEquals(0,reservations.count());}
 @Test void soldOut()throws Exception{long id=stock(0);claim(id,1,"customer-1").andExpect(status().isConflict());assertEquals(0,reservations.count());}
}
