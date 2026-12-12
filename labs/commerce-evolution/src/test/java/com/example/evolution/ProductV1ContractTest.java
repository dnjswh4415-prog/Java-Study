package com.example.evolution;
import org.springframework.beans.factory.annotation.Autowired;
import org.junit.jupiter.api.*;
import java.util.List;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
class ProductV1ContractTest extends EvolutionContractSupport {
 @Autowired ProductRepository products;
 @BeforeEach void fixture(){
  products.deleteAll();
  products.saveAllAndFlush(List.of(new Product(30,"Keyboard",39000,true),new Product(10,"Mouse",19000,true),new Product(20,"Hidden",1000,false),new Product(40,"Monitor",199000,true)));
 }
 @Test void activeProductsAreSortedAndPageIsStable()throws Exception{
  mvc.perform(get("/api/products?page=0&size=2")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2)).andExpect(jsonPath("$[0].id").value(10)).andExpect(jsonPath("$[1].id").value(30));
  mvc.perform(get("/api/products?page=1&size=2")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].id").value(40));
 }
 @Test void detailHasExactPublicValues()throws Exception{
  mvc.perform(get("/api/products/10")).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(10)).andExpect(jsonPath("$.name").value("Mouse")).andExpect(jsonPath("$.price").value(19000)).andExpect(jsonPath("$.active").doesNotExist());
 }
 @Test void inactiveAndUnknownAreNotFound()throws Exception{
  for(long id:new long[]{20,999})mvc.perform(get("/api/products/"+id)).andExpect(status().isNotFound());
 }
 @Test void invalidPaginationIsBadRequest()throws Exception{
  for(String query:List.of("page=-1","page=10001","size=0","size=101","page=oops"))mvc.perform(get("/api/products?"+query)).andExpect(status().isBadRequest());
 }
 @Test void emptyPageReturnsEmptyArray()throws Exception{
  mvc.perform(get("/api/products?page=9&size=2")).andExpect(status().isOk()).andExpect(content().json("[]"));
 }
}
