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
class CouponFullTest{
 static final String PATH="/api/coupons/claims";
 @Autowired MockMvc mvc;@Autowired ProductRepository products;@Autowired ReservationRepository reservations;@Autowired AuditProbe audit;@Autowired ObjectMapper mapper;
 @Autowired javax.sql.DataSource dataSource;
 @BeforeEach void reset()throws Exception{EngineVerification.require(dataSource);audit.reset();reservations.deleteAll();products.deleteAll();}
 long stock(int n){return products.save(new Product(n)).getId();}
 int remaining(long id){return products.findById(id).orElseThrow().getStock();}
 org.springframework.test.web.servlet.ResultActions claim(long id,int n,String key)throws Exception{return mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("productId",id,"quantity",n,"requestKey",key))));}
 List<Integer> race(java.util.concurrent.Callable<Integer> call)throws Exception{try(var pool=Executors.newFixedThreadPool(4)){var start=new CountDownLatch(1);var f=new ArrayList<Future<Integer>>();for(int i=0;i<4;i++)f.add(pool.submit(()->{start.await();return call.call();}));start.countDown();var result=new ArrayList<Integer>();for(var x:f)result.add(x.get(15,TimeUnit.SECONDS));return result;}}

 @Test void onePerCustomerEvenWhenSoldOut()throws Exception{long id=stock(1);String a=claim(id,1,"customer-18").andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();String b=claim(id,1,"customer-18").andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();assertEquals(mapper.readTree(a),mapper.readTree(b));assertEquals(1,reservations.count());assertEquals(0,remaining(id));}
 @Test void customerCanClaimDifferentCampaigns()throws Exception{long a=stock(2),b=stock(2);claim(a,1,"customer-7").andExpect(status().isCreated());claim(b,1,"customer-7").andExpect(status().isCreated());assertEquals(2,reservations.count());assertEquals(1,remaining(a));assertEquals(1,remaining(b));}
 @Test void concurrencyOneCustomer()throws Exception{long id=stock(6);assertEquals(List.of(201,201,201,201),race(()->claim(id,1,"customer-123").andReturn().getResponse().getStatus()));assertEquals(1,reservations.count());assertEquals(5,remaining(id));}
 @Test void unknownCampaign()throws Exception{claim(999999,1,"customer-23").andExpect(status().isNotFound());assertEquals(0,reservations.count());}
}
