package com.example.commerce;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class CommerceContractTest{
 @Autowired javax.sql.DataSource source;
 @Autowired MockMvc mvc;@Autowired ObjectMapper mapper;@Autowired JdbcTemplate db;@Autowired PasswordEncoder encoder;@Autowired CommerceService service;
 @MockitoBean PaymentEvents events;
 @MockitoBean TossTestGateway pg;
 @Autowired PgPaymentService pgService;
 @Autowired PgRefundService refunds;
 @BeforeEach void reset()throws Exception{
  try(var c=source.getConnection()){
   String url=c.getMetaData().getURL();
   if(!(url.startsWith("jdbc:h2:mem:commerce-contract")||url.startsWith("jdbc:mysql://127.0.0.1:33316/course_commerce")&&"course_commerce".equals(c.getCatalog())))throw new IllegalStateException("Refuse to reset non-lab database: "+url);
  }
  db.update("DELETE FROM lab_pg_refunds");db.update("DELETE FROM lab_pg_intents");db.update("DELETE FROM lab_payments");db.update("DELETE FROM lab_orders");db.update("DELETE FROM lab_products");db.update("DELETE FROM lab_consumed_refresh");db.update("DELETE FROM lab_auth_sessions");db.update("DELETE FROM lab_members");
  db.update("INSERT INTO lab_members(username,password_hash,display_name,role) VALUES('lab_admin',?,'Admin','ADMIN')",encoder.encode("admin-pass-123"));
 }
 String register(String user)throws Exception{
  mvc.perform(post("/api/auth/register").contentType("application/json").content(mapper.writeValueAsString(Map.of("username",user,"password","pass12345","displayName",user)))).andExpect(status().isCreated()).andExpect(jsonPath("$.role").value("USER")).andExpect(jsonPath("$.password").doesNotExist());
  return login(user,"pass12345");
 }
 String login(String u,String p)throws Exception{
  var r=mvc.perform(post("/api/auth/login").contentType("application/json").content(mapper.writeValueAsString(Map.of("username",u,"password",p)))).andExpect(status().isOk()).andReturn();
  return "Bearer "+mapper.readTree(r.getResponse().getContentAsString()).path("accessToken").asText();
 }
 long product(String admin,int stock)throws Exception{
  var r=mvc.perform(post("/api/admin/products").header("Authorization",admin).contentType("application/json").content("{\"sku\":\"SKU1\",\"name\":\"Pen\",\"price\":1000,\"stock\":"+stock+"}")).andExpect(status().isCreated()).andReturn();
  return mapper.readTree(r.getResponse().getContentAsString()).path("id").asLong();
 }
 String order(long id,int qty,String key){return "{\"productId\":"+id+",\"quantity\":"+qty+",\"requestKey\":\""+key+"\"}";}
 long place(String token,long p,int n,String key)throws Exception{
  var r=mvc.perform(post("/api/orders").header("Authorization",token).contentType("application/json").content(order(p,n,key))).andExpect(status().isOk()).andReturn();
  return mapper.readTree(r.getResponse().getContentAsString()).path("id").asLong();
 }
 String payment(String key,long amount){return "{\"requestKey\":\""+key+"\",\"amount\":"+amount+"}";}
 @Test void authValidationAndOwnership()throws Exception{
  var user=register("alice");var other=register("bob");
  mvc.perform(get("/api/members/me")).andExpect(status().isUnauthorized());
  mvc.perform(get("/api/members/me").header("Authorization",user+"x")).andExpect(status().isUnauthorized());
  mvc.perform(get("/api/members/me").header("Authorization",user)).andExpect(status().isOk()).andExpect(jsonPath("$.username").value("alice"));
  mvc.perform(patch("/api/members/me").header("Authorization",user).contentType("application/json").content("{\"displayName\":\"New name\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.displayName").value("New name"));
  mvc.perform(post("/api/admin/products").header("Authorization",user).contentType("application/json").content("{}")).andExpect(status().isForbidden());
  mvc.perform(post("/api/auth/login").contentType("application/json").content("{\"username\":\"alice\",\"password\":\"wrong\"}")).andExpect(status().isUnauthorized());
  assertNotEquals("pass12345",db.queryForObject("SELECT password_hash FROM lab_members WHERE username='alice'",String.class));
  long p=product(login("lab_admin","admin-pass-123"),5);long o=place(user,p,1,"order1");
  mvc.perform(get("/api/orders/"+o).header("Authorization",other)).andExpect(status().isNotFound());
  mvc.perform(post("/api/orders/"+o+"/pay").header("Authorization",other).contentType("application/json").content(payment("x",1000))).andExpect(status().isNotFound());
  mvc.perform(post("/api/orders").header("Authorization",user).contentType("application/json").content(order(p,0,"invalid"))).andExpect(status().isBadRequest());
 }
 @Test void refreshRotatesAndReuseRevokesFamily()throws Exception{
  register("alice");
  var login=mvc.perform(post("/api/auth/login").contentType("application/json").content("{\"username\":\"alice\",\"password\":\"pass12345\"}")).andExpect(status().isOk()).andReturn();
  var a=mapper.readTree(login.getResponse().getContentAsString());String old=a.path("refreshToken").asText();
  var body=mapper.writeValueAsString(Map.of("refreshToken",old));
  var next=mvc.perform(post("/api/auth/refresh").contentType("application/json").content(body)).andExpect(status().isOk()).andReturn();
  var b=mapper.readTree(next.getResponse().getContentAsString());assertNotEquals(old,b.path("refreshToken").asText());
  mvc.perform(get("/api/members/me").header("Authorization","Bearer "+a.path("accessToken").asText())).andExpect(status().isUnauthorized());
  mvc.perform(get("/api/members/me").header("Authorization","Bearer "+b.path("accessToken").asText())).andExpect(status().isOk());
  mvc.perform(post("/api/auth/refresh").contentType("application/json").content(body)).andExpect(status().isUnauthorized());
  mvc.perform(get("/api/members/me").header("Authorization","Bearer "+b.path("accessToken").asText())).andExpect(status().isUnauthorized());
  assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM lab_auth_sessions WHERE refresh_hash=?",Integer.class,old));
  String fresh=login("alice","pass12345");
  mvc.perform(post("/api/auth/logout").header("Authorization",fresh)).andExpect(status().isNoContent());
  mvc.perform(get("/api/members/me").header("Authorization",fresh)).andExpect(status().isUnauthorized());
 }
 @Test void productLifecycleAndPage()throws Exception{
  var admin=login("lab_admin","admin-pass-123");var u=register("alice");long p=product(admin,5);
  mvc.perform(patch("/api/admin/products/"+p).header("Authorization",admin).contentType("application/json").content("{\"name\":\"New\",\"price\":1200}")).andExpect(status().isOk()).andExpect(jsonPath("$.price").value(1200));
  mvc.perform(get("/api/products?page=0&size=1").header("Authorization",u)).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(p));
  mvc.perform(delete("/api/admin/products/"+p).header("Authorization",admin)).andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
  mvc.perform(get("/api/products").header("Authorization",u)).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
  mvc.perform(post("/api/orders").header("Authorization",u).contentType("application/json").content(order(p,1,"k"))).andExpect(status().isConflict());
 }
 @Test void orderAndPaymentIdempotencyAndRollback()throws Exception{
  var u=register("alice");long p=product(login("lab_admin","admin-pass-123"),5);
  long id=place(u,p,2,"order1");assertEquals(id,place(u,p,2,"order1"));
  mvc.perform(post("/api/orders").header("Authorization",u).contentType("application/json").content(order(p,3,"order1"))).andExpect(status().isConflict());
  assertEquals(3,db.queryForObject("SELECT stock FROM lab_products WHERE id=?",Integer.class,p));
  mvc.perform(post("/api/orders/"+id+"/pay").header("Authorization",u).contentType("application/json").content(payment("pay1",1999))).andExpect(status().isConflict());
  doThrow(new IllegalStateException("injected failure")).when(events).afterPayment(id);
  long member=db.queryForObject("SELECT id FROM lab_members WHERE username='alice'",Long.class);
  assertThrows(IllegalStateException.class,()->service.pay(member,id,new CommerceController.Pay("pay1",2000L)));
  assertEquals("PENDING",db.queryForObject("SELECT status FROM lab_orders WHERE id=?",String.class,id));
  assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM lab_payments",Integer.class));
  org.mockito.Mockito.reset(events);
  var first=mvc.perform(post("/api/orders/"+id+"/pay").header("Authorization",u).contentType("application/json").content(payment("pay1",2000))).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PAID")).andReturn();
  long pid=mapper.readTree(first.getResponse().getContentAsString()).path("id").asLong();
  mvc.perform(post("/api/orders/"+id+"/pay").header("Authorization",u).contentType("application/json").content(payment("pay1",2000))).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(pid));
  mvc.perform(post("/api/orders/"+id+"/pay").header("Authorization",u).contentType("application/json").content(payment("pay2",2000))).andExpect(status().isConflict());
  assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM lab_payments",Integer.class));
  assertEquals("PAID",db.queryForObject("SELECT status FROM lab_orders WHERE id=?",String.class,id));
 }
 @Test void concurrentOrdersCannotOversell()throws Exception{
  long p=product(login("lab_admin","admin-pass-123"),4);var members=new ArrayList<Long>();
  for(int i=0;i<8;i++){String u="buyer"+i;db.update("INSERT INTO lab_members(username,password_hash,display_name,role) VALUES(?,?,?,'USER')",u,"unused",u);members.add(db.queryForObject("SELECT id FROM lab_members WHERE username=?",Long.class,u));}
  var start=new CountDownLatch(1);var results=new ArrayList<Future<Boolean>>();
  try(var pool=Executors.newFixedThreadPool(8)){
   for(long m:members)results.add(pool.submit(()->{start.await();try{service.order(m,new CommerceController.CreateOrder(p,1,"key"));return true;}catch(org.springframework.web.server.ResponseStatusException e){if(e.getStatusCode().value()!=409)throw e;return false;}}));
   start.countDown();int ok=0;for(var r:results)if(r.get(20,TimeUnit.SECONDS))ok++;assertEquals(4,ok);
  }
  assertEquals(0,db.queryForObject("SELECT stock FROM lab_products WHERE id=?",Integer.class,p));assertEquals(4,db.queryForObject("SELECT COUNT(*) FROM lab_orders",Integer.class));
 }
 @Test void concurrentSameRequestKeyIsExactlyOnce()throws Exception{
  var u=register("alice");long p=product(login("lab_admin","admin-pass-123"),5);
  long member=db.queryForObject("SELECT id FROM lab_members WHERE username='alice'",Long.class);
  var start=new CountDownLatch(1);
  try(var pool=Executors.newFixedThreadPool(2)){
   Callable<Long> work=()->{start.await();return service.order(member,new CommerceController.CreateOrder(p,2,"same")).id();};
   var a=pool.submit(work);var b=pool.submit(work);start.countDown();assertEquals(a.get(15,TimeUnit.SECONDS),b.get(15,TimeUnit.SECONDS));
  }
  assertEquals(3,db.queryForObject("SELECT stock FROM lab_products WHERE id=?",Integer.class,p));assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM lab_orders",Integer.class));
 }
 @Test void pgUncertainResultReconcilesWithoutDuplicatePayment()throws Exception{
  when(pg.enabled()).thenReturn(true);
  var u=register("alice");long p=product(login("lab_admin","admin-pass-123"),5);long order=place(u,p,2,"pg-order");
  long member=db.queryForObject("SELECT id FROM lab_members WHERE username='alice'",Long.class);
  var prepared=pgService.prepare(member,order);assertEquals(2000,prepared.amount());
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->pgService.confirm(member,order,prepared.orderId(),"pay-key",1999));verify(pg,never()).confirm(anyString(),anyString(),anyLong());
  when(pg.confirm(prepared.orderId(),"pay-key",2000)).thenThrow(TossTestGateway.unknown());
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->pgService.confirm(member,order,prepared.orderId(),"pay-key",2000));
  assertEquals("PENDING",db.queryForObject("SELECT status FROM lab_orders WHERE id=?",String.class,order));
  assertEquals("PENDING",db.queryForObject("SELECT state FROM lab_pg_intents WHERE order_id=?",String.class,order));
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->service.pay(member,order,new CommerceController.Pay("fake",2000L)));
  when(pg.lookup("pay-key")).thenReturn(new TossTestGateway.Approval(prepared.orderId(),"pay-key",2001,"DONE"));
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->pgService.reconcile(member,order));
  when(pg.lookup("pay-key")).thenReturn(new TossTestGateway.Approval(prepared.orderId(),"pay-key",2000,"DONE"));
  assertEquals("DONE",pgService.reconcile(member,order).state());assertEquals("DONE",pgService.reconcile(member,order).state());
  assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM lab_payments",Integer.class));assertEquals("PAID",db.queryForObject("SELECT status FROM lab_orders WHERE id=?",String.class,order));
 }
 @Test void fullRefundAndWebhookReplayUseProviderLookup()throws Exception{
  when(pg.enabled()).thenReturn(true);var user=register("alice");String admin=login("lab_admin","admin-pass-123");long product=product(admin,5);long order=place(user,product,2,"refund-order");
  long member=db.queryForObject("SELECT id FROM lab_members WHERE username='alice'",Long.class);
  var intent=pgService.prepare(member,order);
  when(pg.confirm(intent.orderId(),"refund-key",2000)).thenReturn(new TossTestGateway.Approval(intent.orderId(),"refund-key",2000,"DONE"));
  pgService.confirm(member,order,intent.orderId(),"refund-key",2000);
  when(pg.cancel("refund-key",intent.orderId(),"test")).thenThrow(TossTestGateway.unknown());
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->refunds.cancel(member,order,"test"));assertEquals("PENDING",refunds.state(member,order).refundState());
  String payload=mapper.writeValueAsString(Map.of("orderId",intent.orderId(),"paymentKey","refund-key"));
  mvc.perform(post("/api/admin/pg-webhook-rehearsal").header("Authorization",user).contentType("application/json").content(payload)).andExpect(status().isForbidden());
  when(pg.lookup("refund-key")).thenReturn(new TossTestGateway.Approval(intent.orderId(),"refund-key",2000,"PARTIAL_CANCELED"));
  mvc.perform(post("/api/admin/pg-webhook-rehearsal").header("Authorization",admin).contentType("application/json").content(payload)).andExpect(status().isOk()).andExpect(jsonPath("$.refundState").value("PENDING"));
  when(pg.lookup("refund-key")).thenReturn(new TossTestGateway.Approval(intent.orderId(),"refund-key",2000,"CANCELED"));
  mvc.perform(post("/api/admin/pg-webhook-rehearsal").header("Authorization",admin).contentType("application/json").content(payload)).andExpect(status().isOk()).andExpect(jsonPath("$.refundState").value("DONE"));
  assertEquals("DONE",refunds.cancel(member,order,"test").refundState());verify(pg,times(1)).cancel("refund-key",intent.orderId(),"test");
  assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM lab_pg_refunds",Integer.class));assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM lab_payments",Integer.class));assertEquals(3,db.queryForObject("SELECT stock FROM lab_products WHERE id=?",Integer.class,product));
 }
 @Test void databaseConstraintsAreReal(){
  var check=assertThrows(org.springframework.dao.DataAccessException.class,()->db.update("INSERT INTO lab_products(sku,name,price,stock,active) VALUES('bad','bad',1,-1,TRUE)"));
  var checkSql=assertInstanceOf(java.sql.SQLException.class,check.getMostSpecificCause());
  assertTrue("23513".equals(checkSql.getSQLState())||checkSql.getErrorCode()==3819,"Expected CHECK violation, not arbitrary SQL failure: "+checkSql);
  var fk=assertThrows(org.springframework.dao.DataAccessException.class,()->db.update("INSERT INTO lab_orders(member_id,product_id,request_key,quantity,unit_price,status) VALUES(-1,-1,'bad',1,1,'PENDING')"));
  var fkSql=assertInstanceOf(java.sql.SQLException.class,fk.getMostSpecificCause());
  assertTrue("23506".equals(fkSql.getSQLState())||fkSql.getErrorCode()==1452,"Expected FK violation, not arbitrary SQL failure: "+fkSql);
  assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM lab_products",Integer.class));
  assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM lab_orders",Integer.class));
 }
}
