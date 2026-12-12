package com.example.evolution;
import java.util.*;
import java.util.concurrent.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.*;

class ConcurrencyV5ContractTest extends EvolutionContractSupport {
 @Autowired JdbcTemplate jdbc;
 @Autowired ObjectMapper mapper;
 @Autowired ProductRepository products;
 String token;
 static final String ONE="{\"items\":[{\"productId\":10,\"quantity\":1}]}";
 static final String TWO="{\"items\":[{\"productId\":10,\"quantity\":2}]}";
 @BeforeEach void fixture()throws Exception{
  clear();products.deleteAll();
  products.saveAllAndFlush(List.of(new Product(10,"Mouse",19000,true),new Product(20,"Keyboard",39000,true)));
  jdbc.update("INSERT INTO evolution_inventory(product_id,stock) VALUES(10,5),(20,5)");
  token=register();
 }
 @AfterEach void clear(){
  jdbc.update("DELETE FROM evolution_order_lines");jdbc.update("DELETE FROM evolution_orders");jdbc.update("DELETE FROM evolution_inventory");
 }
 String register()throws Exception{
  String body=mapper.writeValueAsString(Map.of("email",UUID.randomUUID()+"@example.com","password","correct-horse-123"));
  mvc.perform(post("/api/members").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated());
  return mapper.readTree(mvc.perform(post("/api/auth/token").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("accessToken").asText();
 }
 MvcResult send(String bearer,String key,String body)throws Exception{
  var request=post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(body).header("Authorization","Bearer "+bearer);
  if(key!=null)request.header("Idempotency-Key",key);
  return mvc.perform(request).andReturn();
 }
 int code(MvcResult r){return r.getResponse().getStatus();}
 long id(MvcResult r)throws Exception{
  assertEquals(201,code(r));long id=mapper.readTree(r.getResponse().getContentAsString()).path("id").asLong();assertTrue(id>0);return id;
 }
 int stock(int product){return jdbc.queryForObject("SELECT stock FROM evolution_inventory WHERE product_id=?",Integer.class,product);}
 int orders(){return jdbc.queryForObject("SELECT COUNT(*) FROM evolution_orders",Integer.class);}
 List<MvcResult> concurrent(List<Callable<MvcResult>> tasks)throws Exception{
  var ready=new CountDownLatch(tasks.size());var start=new CountDownLatch(1);
  try(var pool=Executors.newVirtualThreadPerTaskExecutor()){
   var futures=new ArrayList<Future<MvcResult>>();
   for(var task:tasks)futures.add(pool.submit(()->{ready.countDown();if(!start.await(5,TimeUnit.SECONDS))throw new IllegalStateException("start timeout");return task.call();}));
   try{assertTrue(ready.await(5,TimeUnit.SECONDS));}finally{start.countDown();}
   var results=new ArrayList<MvcResult>();for(var f:futures)results.add(f.get(20,TimeUnit.SECONDS));return results;
  }
 }
 @Test void simultaneousDistinctOrdersNeverOversell()throws Exception{
  var other=register();var tasks=new ArrayList<Callable<MvcResult>>();
  for(int i=0;i<8;i++){String who=i%2==0?token:other;String key=i%3==0?null:"order-"+i;tasks.add(()->send(who,key,ONE));}
  var result=concurrent(tasks);
  assertEquals(5,result.stream().filter(r->code(r)==201).count());assertEquals(3,result.stream().filter(r->code(r)==409).count());
  assertEquals(0,stock(10));assertEquals(5,orders());
 }
 @Test void sameKeyConcurrentRequestsCreateExactlyOneOrder()throws Exception{
  var tasks=new ArrayList<Callable<MvcResult>>();
  for(int i=0;i<6;i++)tasks.add(()->send(token,"retry-same",TWO));
  var result=concurrent(tasks);var ids=new HashSet<Long>();for(var r:result)ids.add(id(r));
  assertEquals(1,ids.size());assertEquals(3,stock(10));assertEquals(1,orders());
 }
 @Test void sequentialReplayReturnsOriginalOrderEvenWhenSoldOut()throws Exception{
  String body="{\"items\":[{\"productId\":10,\"quantity\":5}]}";
  long first=id(send(token,"last",body));assertEquals(first,id(send(token,"last",body)));
  assertEquals(0,stock(10));assertEquals(1,orders());
 }
 @Test void changedPayloadWithSameKeyIsConflict()throws Exception{
  id(send(token,"conflict",ONE));assertEquals(409,code(send(token,"conflict",TWO)));
  assertEquals(4,stock(10));assertEquals(1,orders());
 }
 @Test void keysAreScopedToMemberAndCaseSensitive()throws Exception{
  long a=id(send(token,"Key",ONE));long b=id(send(register(),"Key",ONE));long c=id(send(token,"key",ONE));
  assertEquals(3,Set.of(a,b,c).size());assertEquals(2,stock(10));assertEquals(3,orders());
 }
 @Test void failedOrderDoesNotConsumeKeyOrStock()throws Exception{
  jdbc.update("UPDATE evolution_inventory SET stock=0 WHERE product_id=20");
  String body="{\"items\":[{\"productId\":10,\"quantity\":1},{\"productId\":20,\"quantity\":1}]}";
  assertEquals(409,code(send(token,"failed",body)));assertEquals(5,stock(10));assertEquals(0,orders());
  jdbc.update("UPDATE evolution_inventory SET stock=1 WHERE product_id=20");
  id(send(token,"failed",body));assertEquals(4,stock(10));assertEquals(0,stock(20));assertEquals(1,orders());
 }
 @Test void oppositeItemOrderUsesConsistentLockOrderAndCanonicalReplay()throws Exception{
  String a="{\"items\":[{\"productId\":10,\"quantity\":1},{\"productId\":20,\"quantity\":1}]}";
  String b="{\"items\":[{\"productId\":20,\"quantity\":1},{\"productId\":10,\"quantity\":1}]}";
  String other=register();
  var r=concurrent(List.of(()->send(token,"multi",a),()->send(other,"multi",b)));
  long first=id(r.get(0));assertNotEquals(first,id(r.get(1)));assertEquals(first,id(send(token,"multi",b)));
  assertEquals(3,stock(10));assertEquals(3,stock(20));assertEquals(2,orders());
 }
 @Test void invalidKeyAndLegacyUnkeyedContractStayDistinct()throws Exception{
  for(String key:List.of("bad key","x".repeat(65),"bad!"))assertEquals(400,code(send(token,key,ONE)));
  assertEquals(5,stock(10));assertEquals(0,orders());
  long a=id(send(token,null,ONE));long b=id(send(token,null,ONE));assertNotEquals(a,b);assertEquals(3,stock(10));assertEquals(2,orders());
 }
}
