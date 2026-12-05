package com.example.springcourse;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"lab.max-page-size=2","lab.demo-password=local-test-only"})
@AutoConfigureMockMvc
class SpringLabTest {
    @Autowired MockMvc mvc;
    @Autowired ItemService service;
    @Autowired ItemRepository repository;
    @Autowired ReservationRepository reservations;
    @Autowired LabSettings settings;
    @Autowired ApplicationContext context;
    @BeforeEach void reset(){reservations.deleteAll();repository.deleteAll();}
    @Test void configurationIsBound(){assertEquals(2,settings.maxPageSize());assertSame(service,context.getBean(ItemService.class));}
    @Test void httpReturnsJsonAndNotFound()throws Exception{
        long id=service.create("pen",3).id();
        mvc.perform(get("/api/items/"+id)).andExpect(status().isOk())
           .andExpect(jsonPath("$.name").value("pen")).andExpect(jsonPath("$.quantity").value(3))
           .andExpect(jsonPath("$.version").doesNotExist());
        mvc.perform(get("/api/items/999999")).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("ITEM_MISSING"));
    }
    @Test void renamePersistsAcrossTransactions(){
        long id=service.create("old",2).id();service.rename(id,"new");
        assertEquals("new",repository.findById(id).orElseThrow().getName());
    }
    @Test void securityEnforcesRolesAndCsrf()throws Exception{
        String json="{\"name\":\"pen\",\"quantity\":3}";
        mvc.perform(post("/api/items").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/items").with(httpBasic("learner","local-test-only")).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json)).andExpect(status().isForbidden());
        mvc.perform(post("/api/items").with(httpBasic("admin","local-test-only")).contentType(MediaType.APPLICATION_JSON).content(json)).andExpect(status().isForbidden());
        mvc.perform(post("/api/items").with(httpBasic("admin","local-test-only")).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json)).andExpect(status().isCreated());
        assertEquals(1,repository.count());
    }
    @Test void validationAndConflictAreDifferent()throws Exception{
        mvc.perform(post("/api/items").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
          .content("{\"name\":\"  \", \"quantity\":3}")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        long id=service.create("pen",2).id();
        mvc.perform(post("/api/items/"+id+"/reserve").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
          .content("{\"amount\":3}")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("STOCK_CONFLICT"));
        assertEquals(2,repository.findById(id).orElseThrow().getQuantity());assertEquals(0,reservations.count());
    }
    @Test void successfulReservationPersistsBothChanges(){
        long id=service.create("pen",5).id();service.reserve(id,2);
        assertEquals(3,repository.findById(id).orElseThrow().getQuantity());assertEquals(1,reservations.count());
    }
    @Test void paginationIsBoundedAndOrdered()throws Exception{
        long a=service.create("a",1).id(),b=service.create("b",1).id(),c=service.create("c",1).id();
        mvc.perform(get("/api/items").param("page","0").param("size","2")).andExpect(status().isOk())
          .andExpect(jsonPath("$.items[0].id").value(a)).andExpect(jsonPath("$.items[1].id").value(b)).andExpect(jsonPath("$.total").value(3));
        mvc.perform(get("/api/items").param("page","1").param("size","2")).andExpect(status().isOk())
          .andExpect(jsonPath("$.items[0].id").value(c)).andExpect(jsonPath("$.items.length()").value(1));
        mvc.perform(get("/api/items").param("size","3")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/items")).andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(2));
    }
}
