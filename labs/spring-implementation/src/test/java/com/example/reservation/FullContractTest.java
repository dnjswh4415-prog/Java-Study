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
class FullContractTest{
 @Autowired MockMvc mvc;@Autowired ProductRepository products;@Autowired ReservationRepository reservations;@Autowired ReservationService service;@Autowired AuditProbe audit;@Autowired ObjectMapper mapper;
 @Autowired javax.sql.DataSource dataSource;
 @BeforeEach void reset()throws Exception{EngineVerification.require(dataSource);audit.reset();reservations.deleteAll();products.deleteAll();}
 @Test void missingAndInvalidFieldsAreRejected()throws Exception{
  long id=products.save(new Product(50)).getId();
  for(String json:List.of("{}", "{\"productId\":"+id+",\"quantity\":1,\"requestKey\":\"bad key\"}", "{\"productId\":"+id+",\"quantity\":1001,\"requestKey\":\"x\"}"))
   mvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON).content(json)).andExpect(status().isBadRequest());
  assertEquals(0,reservations.count());assertEquals(50,products.findById(id).orElseThrow().getStock());
 }
 @Test void retryReturnsSameReservationEvenAfterStockIsGone(){
  long id=products.save(new Product(2)).getId();var first=service.reserve(id,2,"retry-1");var replay=service.reserve(id,2,"retry-1");assertEquals(first,replay);assertEquals(1,reservations.count());assertEquals(0,products.findById(id).orElseThrow().getStock());
 }
 @Test void changedPayloadConflictsAndKeyIsScopedToProduct(){
  long a=products.save(new Product(7)).getId(),b=products.save(new Product(7)).getId();service.reserve(a,2,"same");
  var e=assertThrows(ReservationError.class,()->service.reserve(a,3,"same"));assertEquals(409,e.status());assertEquals("KEY_CONFLICT",e.getMessage());
  service.reserve(b,3,"same");assertEquals(2,reservations.count());assertEquals(5,products.findById(a).orElseThrow().getStock());assertEquals(4,products.findById(b).orElseThrow().getStock());
 }
 @Test void downstreamFailureRollsBackBothWrites(){
  long id=products.save(new Product(9)).getId();audit.failNext();assertThrows(IllegalStateException.class,()->service.reserve(id,4,"rollback"));
  assertEquals(9,products.findById(id).orElseThrow().getStock());assertEquals(0,reservations.count());service.reserve(id,4,"rollback");assertEquals(5,products.findById(id).orElseThrow().getStock());assertEquals(1,reservations.count());
 }
 List<Object> race(long product,boolean same)throws Exception{
  try(var pool=Executors.newFixedThreadPool(6)){
   var start=new CountDownLatch(1);var futures=new ArrayList<Future<Object>>();
   for(int i=0;i<6;i++){final int n=i;futures.add(pool.submit(()->{start.await();try{return service.reserve(product,1,same?"shared":"race-"+n);}catch(ReservationError e){return e.getMessage();}}));}
   start.countDown();var results=new ArrayList<Object>();for(var f:futures)results.add(f.get(15,TimeUnit.SECONDS));return results;
  }
 }
 @Test void concurrentDifferentRequestsCannotOversell()throws Exception{
  long id=products.save(new Product(3)).getId();var result=race(id,false);assertEquals(3,result.stream().filter(x->x instanceof ReservationView).count());assertEquals(3,result.stream().filter("STOCK_CONFLICT"::equals).count());assertEquals(3,reservations.count());assertEquals(0,products.findById(id).orElseThrow().getStock());
 }
 @Test void concurrentSameRequestIsAppliedOnce()throws Exception{
  long id=products.save(new Product(8)).getId();var result=race(id,true);assertTrue(result.stream().allMatch(x->x instanceof ReservationView));assertEquals(1,result.stream().distinct().count());assertEquals(1,reservations.count());assertEquals(7,products.findById(id).orElseThrow().getStock());
 }
}
