package com.example.reservation;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.concurrent.*;
import javax.sql.DataSource;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class BundleFullTest {
    @Autowired MockMvc mvc;
    @Autowired ProductRepository products;
    @Autowired ReservationRepository reservations;
    @Autowired AuditProbe audit;
    @Autowired ObjectMapper mapper;
    @Autowired DataSource dataSource;
    long a,b;

    @BeforeEach void reset() throws Exception {
        EngineVerification.require(dataSource);
        audit.reset();
        reservations.deleteAll();
        products.deleteAll();
        a=stock(5);
        b=stock(3);
    }

    long stock(int n) { return products.save(new Product(n)).getId(); }
    int remaining(long id) { return products.findById(id).orElseThrow().getStock(); }
    void state(int left,int right,int rows) {
        assertEquals(left,remaining(a));
        assertEquals(right,remaining(b));
        assertEquals(rows,reservations.count());
    }
    ResultActions send(Object body) throws Exception {
        return mvc.perform(post("/api/bundles").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(body)));
    }
    ResultActions reserve(long x,long y,int n,String key) throws Exception {
        return send(Map.of("firstId",x,"secondId",y,"quantity",n,"requestKey",key));
    }
    Reservation check(long id,long other,String key,int amount) {
        var row=reservations.findByProductIdAndRequestKey(id,key+":"+other).orElseThrow();
        assertEquals(amount,row.getQuantity());
        return row;
    }
    @Test void pairPersists() throws Exception {
        var result=reserve(b,a,2,"pair_1").andExpect(status().isCreated());
        state(3,1,2);
        result.andExpect(jsonPath("$.lowerReservationId").value(check(a,b,"pair_1",2).getId()))
              .andExpect(jsonPath("$.higherReservationId").value(check(b,a,"pair_1",2).getId()));
    }
    @Test void rejectSameProduct() throws Exception {
        reserve(a,a,1,"same").andExpect(status().isBadRequest());
        state(5,3,0);
    }
    @Test void rejectMalformed() throws Exception {
        send(Map.of("firstId",a,"secondId",b,"quantity",1)).andExpect(status().isBadRequest());
        reserve(0,b,1,"zero").andExpect(status().isBadRequest());
        reserve(a,b,0,"bad").andExpect(status().isBadRequest());
        reserve(a,b,1001,"bad").andExpect(status().isBadRequest());
        reserve(a,b,1,"a".repeat(33)).andExpect(status().isBadRequest());
        reserve(a,b,1,"A!").andExpect(status().isBadRequest());
        state(5,3,0);
    }
    @Test void acceptLimits() throws Exception {
        long x=stock(1000),y=stock(1000);
        reserve(x,y,1000,"a".repeat(32)).andExpect(status().isCreated());
        assertEquals(0,remaining(x));
        assertEquals(0,remaining(y));
        state(5,3,2);
    }
    @Test void absentProduct() throws Exception {
        reserve(a,b+100000,1,"missing").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PRODUCT_MISSING"));
        state(5,3,0);
    }
    @Test void partialStockFailure() throws Exception {
        reserve(a,b,4,"low").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STOCK_CONFLICT"));
        state(5,3,0);
        reserve(a,b,1,"low").andExpect(status().isCreated());
        state(4,2,2);
    }
    @Test void reverseReplay() throws Exception {
        reserve(a,b,3,"again").andExpect(status().isCreated());
        var left=check(a,b,"again",3);
        var right=check(b,a,"again",3);
        reserve(b,a,3,"again").andExpect(status().isCreated())
                .andExpect(jsonPath("$.lowerReservationId").value(left.getId()))
                .andExpect(jsonPath("$.higherReservationId").value(right.getId()));
        state(2,0,2);
    }
    @Test void changedQuantity() throws Exception {
        reserve(a,b,2,"k").andExpect(status().isCreated());
        reserve(b,a,3,"k").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("KEY_CONFLICT"));
        state(3,1,2);
    }
    @Test void overlappingPair() throws Exception {
        long c=stock(4);
        reserve(a,b,1,"k").andExpect(status().isCreated());
        reserve(a,c,2,"k").andExpect(status().isCreated());
        check(a,b,"k",1);
        check(a,c,"k",2);
        assertEquals(2,remaining(c));
        state(2,2,4);
    }
    @Test void auditRollback() throws Exception {
        audit.failNext();
        var failure=assertThrows(jakarta.servlet.ServletException.class,()->reserve(a,b,2,"retry"));
        assertInstanceOf(IllegalStateException.class,failure.getCause());
        state(5,3,0);
        reserve(b,a,2,"retry").andExpect(status().isCreated());
        state(3,1,2);
    }
    List<Integer> race(boolean duplicate) throws Exception {
        try(var pool=Executors.newFixedThreadPool(4)){
            var gate=new CyclicBarrier(4);
            var tasks=new ArrayList<Future<Integer>>();
            for(int n=0;n<4;n++){
                int slot=n;
                tasks.add(pool.submit(()->{
                    gate.await(5,TimeUnit.SECONDS);
                    return reserve(slot%2==0?a:b,slot%2==0?b:a,1,duplicate?"one":"key"+slot)
                            .andReturn().getResponse().getStatus();
                }));
            }
            var results=new ArrayList<Integer>();
            for(var task:tasks)results.add(task.get(15,TimeUnit.SECONDS));
            Collections.sort(results);
            return results;
        }
    }
    @Test void simultaneousReplay() throws Exception {
        assertEquals(List.of(201,201,201,201),race(true));
        state(4,2,2);
    }
    @Test void simultaneousScarcity() throws Exception {
        assertEquals(List.of(201,201,201,409),race(false));
        state(2,0,6);
    }
}
