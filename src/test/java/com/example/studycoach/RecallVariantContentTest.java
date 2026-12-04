package com.example.studycoach;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.annotation.*;

import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RecallVariantContentTest {
    @Test void javaSuppressionAndNullSafeStringComparisonsMatchEditorialPremises() {
        class Resource implements AutoCloseable {
            @Override public void close() { throw new IllegalArgumentException("close"); }
        }
        var primary=assertThrows(IllegalStateException.class,()->{
            try(var resource=new Resource()) {throw new IllegalStateException("body");}
        });
        assertEquals("body",primary.getMessage());
        assertEquals(1,primary.getSuppressed().length);
        assertInstanceOf(IllegalArgumentException.class,primary.getSuppressed()[0]);
        assertEquals("close",primary.getSuppressed()[0].getMessage());
        String input=null;
        assertThrows(NullPointerException.class,()->input.equals("go"));
        assertFalse(Objects.equals(input,"go"));
        assertTrue(Objects.equals(null,null));
    }

    @Test void sqlJoinConditionKeepsUnpaidOnlyCustomersAndDefaultForeignKeyRejectsParentDelete() {
        var db=new SimpleDriverDataSource(new org.h2.Driver(),"jdbc:h2:mem:recall-variant-content;DB_CLOSE_DELAY=-1","sa","");
        var jdbc=new JdbcTemplate(db);
        jdbc.execute("CREATE TABLE customers(id INT PRIMARY KEY)");
        jdbc.execute("CREATE TABLE orders(id INT PRIMARY KEY,customer_id INT REFERENCES customers(id),status VARCHAR(10))");
        jdbc.execute("INSERT INTO customers VALUES(1),(2),(3)");
        jdbc.execute("INSERT INTO orders VALUES(10,1,'PAID'),(11,2,'UNPAID')");
        var correct=jdbc.queryForList("SELECT c.id,COUNT(o.id) AS n FROM customers c LEFT JOIN orders o ON o.customer_id=c.id AND o.status='PAID' GROUP BY c.id ORDER BY c.id");
        assertEquals(3,correct.size());
        assertEquals(1L,correct.get(0).get("N"));
        assertEquals(0L,correct.get(1).get("N"));
        assertEquals(0L,correct.get(2).get("N"));
        assertEquals(1,jdbc.queryForList("SELECT c.id FROM customers c LEFT JOIN orders o ON o.customer_id=c.id WHERE o.status='PAID' GROUP BY c.id").size());
        assertEquals(2,jdbc.queryForList("SELECT c.id FROM customers c LEFT JOIN orders o ON o.customer_id=c.id WHERE o.status='PAID' OR o.id IS NULL GROUP BY c.id").size());
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->jdbc.update("DELETE FROM customers WHERE id=1"));
        jdbc.update("DELETE FROM orders WHERE customer_id=1");
        assertEquals(1,jdbc.update("DELETE FROM customers WHERE id=1"));
    }

    @RestController
    static class Examples {
        @GetMapping("/content/books/{bookId}") String book(@PathVariable("bookId") Long id) {return id.toString();}
        @PostMapping("/content/orders") String order(@Valid @RequestBody Order request) {return request.address().city();}
    }
    record Address(@NotBlank String city) {}
    record Order(@Valid @NotNull Address address) {}

    @Test void mvcNumericPathAndNestedValidationMatchDefaultResponses() throws Exception {
        try(var validator=new LocalValidatorFactoryBean()) {
            validator.afterPropertiesSet();
            var mvc=MockMvcBuilders.standaloneSetup(new Examples()).setValidator(validator).build();
            mvc.perform(get("/content/books/17")).andExpect(status().isOk());
            mvc.perform(get("/content/books/abc")).andExpect(status().isBadRequest());
            for(String body:new String[]{"{\"address\":{\"city\":\"\"}}","{\"address\":null}"})
                mvc.perform(post("/content/orders").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
            mvc.perform(post("/content/orders").contentType(MediaType.APPLICATION_JSON).content("{\"address\":{\"city\":\"Seoul\"}}")).andExpect(status().isOk());
        }
    }
}
