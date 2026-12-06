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
class PublicContractTest{
 @Autowired MockMvc mvc;@Autowired ProductRepository products;@Autowired ReservationRepository reservations;@Autowired AuditProbe audit;@Autowired ObjectMapper mapper;
 @Autowired javax.sql.DataSource dataSource;
 @BeforeEach void reset()throws Exception{EngineVerification.require(dataSource);audit.reset();reservations.deleteAll();products.deleteAll();}
 String payload(long id,int quantity,String key)throws Exception{return mapper.writeValueAsString(Map.of("productId",id,"quantity",quantity,"requestKey",key));}
 @Test void createsAndPersistsReservation()throws Exception{
  long id=products.save(new Product(7)).getId();mvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON).content(payload(id,3,"public-1"))).andExpect(status().isCreated()).andExpect(jsonPath("$.productId").value(id)).andExpect(jsonPath("$.quantity").value(3)).andExpect(jsonPath("$.requestKey").value("public-1"));
  assertEquals(4,products.findById(id).orElseThrow().getStock());assertEquals(1,reservations.count());
 }
 @Test void invalidInputDoesNotMutate()throws Exception{
  long id=products.save(new Product(7)).getId();mvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON).content(payload(id,0,"p"))).andExpect(status().isBadRequest());assertEquals(7,products.findById(id).orElseThrow().getStock());assertEquals(0,reservations.count());
 }
 @Test void missingProductIsNotFound()throws Exception{mvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON).content(payload(999999,1,"public-3"))).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PRODUCT_MISSING"));assertEquals(0,reservations.count());}
 @Test void insufficientStockDoesNotMutate()throws Exception{long id=products.save(new Product(2)).getId();mvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON).content(payload(id,3,"public-4"))).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("STOCK_CONFLICT"));assertEquals(2,products.findById(id).orElseThrow().getStock());assertEquals(0,reservations.count());}
}
