package com.example.evolution;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;
class OrderV4ContractTest extends EvolutionContractSupport {
 @Autowired JdbcTemplate jdbc;
 @Autowired ObjectMapper mapper;
 @Autowired ProductRepository products;
 static final String PASSWORD="correct-horse-123";
 String token;
 @BeforeEach void fixture()throws Exception{
  clearOrders();products.deleteAll();
  products.saveAllAndFlush(List.of(new Product(10,"Mouse",19000,true),new Product(20,"Keyboard",39000,true),new Product(30,"Hidden",1000,false)));
  jdbc.update("INSERT INTO evolution_inventory(product_id,stock) VALUES(10,5),(20,1),(30,10)");
  token=register();
 }
 @AfterEach void clearOrders(){
  jdbc.update("DELETE FROM evolution_order_lines");jdbc.update("DELETE FROM evolution_orders");jdbc.update("DELETE FROM evolution_inventory");
 }
 String register()throws Exception{
  String email=UUID.randomUUID()+"@example.com";
  String body=mapper.writeValueAsString(Map.of("email",email,"password",PASSWORD));
  mvc.perform(post("/api/members").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated());
  var response=mvc.perform(post("/api/auth/token").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk()).andReturn().getResponse();
  return mapper.readTree(response.getContentAsString()).path("accessToken").asText();
 }
 ResultActions order(String bearer,String body)throws Exception{
  var request=post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(body);
  if(bearer!=null)request.header("Authorization","Bearer "+bearer);
  return mvc.perform(request);
 }
 int stock(long id){return jdbc.queryForObject("SELECT stock FROM evolution_inventory WHERE product_id=?",Integer.class,id);}
 int orderCount(){return jdbc.queryForObject("SELECT COUNT(*) FROM evolution_orders",Integer.class);}
 long createOne()throws Exception{
  return mapper.readTree(order(token,"{\"items\":[{\"productId\":10,\"quantity\":1}]}").andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("id").asLong();
 }
 @Test void multiItemOrderPersistsAndDeductsStock()throws Exception{
  order(token,"{\"items\":[{\"productId\":20,\"quantity\":1},{\"productId\":10,\"quantity\":2}]}").andExpect(status().isCreated()).andExpect(jsonPath("$.total").value(77000)).andExpect(jsonPath("$.items.length()").value(2));
  assertEquals(3,stock(10));assertEquals(0,stock(20));assertEquals(1,orderCount());
  assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM evolution_order_lines",Integer.class));
 }
 @Test void serverPriceOverridesClientAndSnapshotSurvivesPriceChange()throws Exception{
  var result=order(token,"{\"items\":[{\"productId\":10,\"quantity\":2,\"unitPrice\":1}],\"total\":2}").andExpect(status().isCreated()).andExpect(jsonPath("$.total").value(38000)).andReturn().getResponse();
  long id=mapper.readTree(result.getContentAsString()).path("id").asLong();
  jdbc.update("UPDATE evolution_products SET price=99000 WHERE id=10");
  mvc.perform(get("/api/orders/"+id).header("Authorization","Bearer "+token)).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(38000)).andExpect(jsonPath("$.items[0].unitPrice").value(19000));
 }
 @Test void insufficientSecondItemRollsBackFirstDeduction()throws Exception{
  order(token,"{\"items\":[{\"productId\":10,\"quantity\":2},{\"productId\":20,\"quantity\":2}]}").andExpect(status().isConflict());
  assertEquals(5,stock(10));assertEquals(1,stock(20));assertEquals(0,orderCount());
 }
 @Test void invalidItemsNeverChangeStock()throws Exception{
  for(String body:List.of("{\"items\":[]}","{\"items\":[{\"productId\":10,\"quantity\":0}]}","{\"items\":[{\"productId\":10,\"quantity\":101}]}","{\"items\":[{\"productId\":10,\"quantity\":1},{\"productId\":10,\"quantity\":1}]}","{\"items\":[{\"productId\":10}]}"))order(token,body).andExpect(status().isBadRequest());
  assertEquals(5,stock(10));assertEquals(0,orderCount());
 }
 @Test void inactiveOrUnknownProductsCannotBeOrdered()throws Exception{
  for(int id:new int[]{30,999})order(token,"{\"items\":[{\"productId\":"+id+",\"quantity\":1}]}").andExpect(status().isNotFound());
  assertEquals(10,stock(30));assertEquals(0,orderCount());
 }
 @Test void anonymousOrderRequestsAreRejected()throws Exception{
  order(null,"{\"items\":[{\"productId\":10,\"quantity\":1}]}").andExpect(status().isUnauthorized());
  mvc.perform(get("/api/orders/1")).andExpect(status().isUnauthorized());assertEquals(0,orderCount());
 }
 @Test void onlyOwnerCanReadOrderAndMissingOrderReturns404()throws Exception{
  long id=createOne();String other=register();
  mvc.perform(get("/api/orders/"+id).header("Authorization","Bearer "+token)).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id));
  mvc.perform(get("/api/orders/"+id).header("Authorization","Bearer "+other)).andExpect(status().isNotFound());
  mvc.perform(get("/api/orders/999999999").header("Authorization","Bearer "+token)).andExpect(status().isNotFound());
 }
 @Test void exactStockThenSoldOutIsConsistent()throws Exception{
  order(token,"{\"items\":[{\"productId\":10,\"quantity\":5}]}").andExpect(status().isCreated());
  order(token,"{\"items\":[{\"productId\":10,\"quantity\":1}]}").andExpect(status().isConflict());
  assertEquals(0,stock(10));assertEquals(1,orderCount());
 }
}
