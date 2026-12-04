package com.example.studycoach;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Executable examples, not expert review or measurement of learning gains. */
class V1TargetedPracticeContentTest {
    @Test void resourceClosesOnFailureAndStringContentComparisonIsNotReferenceComparison() {
        int[] closes = {0};
        record Resource(int[] counter) implements AutoCloseable {
            public void close() { counter[0]++; }
        }
        assertThrows(IllegalStateException.class, () -> {
            try (var resource = new Resource(closes)) { throw new IllegalStateException("body failed"); }
        });
        assertEquals(1, closes[0]);
        String expected = new String("ready"), input = new String("ready");
        assertFalse(input == expected);
        assertTrue(input.equals(expected));
        assertEquals("Aa".hashCode(), "BB".hashCode());
        assertFalse("Aa".equals("BB"));
    }

    @RestController
    public static class BindingExample {
        @GetMapping(value="/books/{bookId}", produces=MediaType.TEXT_PLAIN_VALUE)
        public String book(@PathVariable("bookId") Long id, @RequestParam("edition") int edition) {
            return id + ":" + edition;
        }
    }

    @Test void pathAndQueryBindToTheirDeclaredSources() throws Exception {
        var mvc = MockMvcBuilders.standaloneSetup(new BindingExample()).build();
        mvc.perform(get("/books/17?edition=2")).andExpect(status().isOk()).andExpect(content().string("17:2"));
        mvc.perform(get("/books/17")).andExpect(status().isBadRequest());
    }

    @Test void h2CountsNullableJoinedKeysAndChecksNullableForeignKeys() {
        var db = new SimpleDriverDataSource(new org.h2.Driver(), "jdbc:h2:mem:v1_targeted_sql;DB_CLOSE_DELAY=-1", "sa", "");
        var jdbc = new JdbcTemplate(db);
        jdbc.execute("CREATE TABLE customers(id INT PRIMARY KEY)");
        jdbc.execute("CREATE TABLE orders(id INT PRIMARY KEY,customer_id INT REFERENCES customers(id))");
        jdbc.update("INSERT INTO customers VALUES (7),(8)");
        jdbc.update("INSERT INTO orders VALUES (1,7),(2,7)");
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(o.id) FROM customers c LEFT JOIN orders o ON o.customer_id=c.id WHERE c.id=8", Integer.class));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM customers c LEFT JOIN orders o ON o.customer_id=c.id WHERE c.id=8", Integer.class));
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(o.id) FROM customers c LEFT JOIN orders o ON o.customer_id=c.id WHERE c.id=7", Integer.class));
        assertEquals(1, jdbc.update("INSERT INTO orders VALUES (3,NULL)"));
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class, () -> jdbc.update("INSERT INTO orders VALUES (4,9)"));
    }
}
