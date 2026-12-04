package com.example.studycoach;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Executable examples support editorial review; they do NOT establish test validity or learning gains. */
class DiagnosticVariantContentTest {
    private static SimpleDriverDataSource db(String name) {
        return new SimpleDriverDataSource(new org.h2.Driver(), "jdbc:h2:mem:" + name + ";DB_CLOSE_DELAY=-1", "sa", "");
    }

    @Test void authoredAnswerPositionsAreExplicitAndChoicesAreDistinct() {
        var db = db("variant_content_seed");
        var scripts = new ResourceDatabasePopulator();
        for (String name : List.of("schema.sql", "schema-curriculum.sql", "schema-v1-concepts.sql", "schema-v1-variants.sql",
                "data.sql", "data-curriculum.sql", "data-v1.sql", "data-v1-concepts.sql", "data-v1-variants.sql"))
            scripts.addScript(new ClassPathResource(name));
        scripts.execute(db);
        var jdbc = new JdbcTemplate(db);
        Map<Integer,Integer> expected = Map.ofEntries(Map.entry(115,2),Map.entry(116,4),Map.entry(117,1),Map.entry(118,3),
                Map.entry(215,2),Map.entry(216,4),Map.entry(217,1),Map.entry(218,3),
                Map.entry(315,2),Map.entry(316,4),Map.entry(317,1),Map.entry(318,3));
        expected.forEach((id, key) -> {
            assertEquals(key, jdbc.queryForObject("SELECT correct_choice FROM questions WHERE id=?", Integer.class, id));
            var options = jdbc.queryForMap("SELECT option_a,option_b,option_c,option_d FROM questions WHERE id=?", id);
            assertEquals(4, options.values().stream().distinct().count());
        });
    }

    @Test void javaScenariosRunAsExplained() {
        List<String> closed = new ArrayList<>();
        record Resource(String name, List<String> log) implements AutoCloseable {
            public void close() { log.add(name); }
        }
        try (var a = new Resource("A", closed); var b = new Resource("B", closed)) {
            assertTrue(closed.isEmpty());
        }
        assertEquals(List.of("B", "A"), closed);
        String a = new String("coach"), b = new String("coach");
        assertFalse(a == b);
        assertTrue(a.equals(b));
        var name = new StringBuilder("A");
        var names = List.of(name);
        name.append("B");
        assertEquals("AB", names.getFirst().toString());
        assertThrows(UnsupportedOperationException.class, () -> names.add(new StringBuilder()));
        var sent = new ArrayList<String>();
        new ReportService(sent::add).send("report");
        assertEquals(List.of("report"), sent);
    }

    interface Mailer { void send(String content); }
    record ReportService(Mailer mailer) { void send(String content) { mailer.send(content); } }
    public record CreateRequest(@NotBlank String name) {}
    @RestController
    public static class ExampleController {
        @GetMapping("/orders/{orderId}")
        public Long order(@PathVariable("orderId") Long id) { return id; }
        @PostMapping("/requests")
        public String create(@Valid @RequestBody CreateRequest request) { return request.name(); }
    }

    @Test void mvcDistinguishesPathFromQueryAndRejectsBlankDto() throws Exception {
        try (var validator = new LocalValidatorFactoryBean()) {
            validator.afterPropertiesSet();
            var mvc = MockMvcBuilders.standaloneSetup(new ExampleController()).setValidator(validator).build();
            mvc.perform(get("/orders/42?orderId=99")).andExpect(status().isOk()).andExpect(content().string("42"));
            mvc.perform(post("/requests").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"   \"}"))
                    .andExpect(status().isBadRequest());
            mvc.perform(post("/requests").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"valid\"}"))
                    .andExpect(status().isOk());
        }
    }

    @Test void sqlExamplesHaveExpectedResultsInH2AndSameTransactionRollsBack() {
        var db = db("variant_content_sql");
        var jdbc = new JdbcTemplate(db);
        jdbc.execute("CREATE TABLE amounts(amount INT)");
        jdbc.update("INSERT INTO amounts VALUES (10),(NULL),(20)");
        assertEquals(3, jdbc.queryForObject("SELECT COUNT(*) FROM amounts", Integer.class));
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(amount) FROM amounts", Integer.class));
        jdbc.execute("CREATE TABLE employees(dept VARCHAR(10),salary INT)");
        jdbc.update("INSERT INTO employees VALUES ('A',600),('A',500),('B',1000)");
        assertEquals(List.of("A"), jdbc.queryForList("SELECT dept FROM employees GROUP BY dept HAVING SUM(salary)>1000", String.class));
        jdbc.execute("CREATE TABLE customers(id INT PRIMARY KEY)");
        jdbc.execute("CREATE TABLE orders(customer_id INT REFERENCES customers(id))");
        jdbc.update("INSERT INTO customers VALUES (1)");
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class, () -> jdbc.update("INSERT INTO orders VALUES (9)"));
        jdbc.execute("CREATE TABLE stock(qty INT)");
        jdbc.update("INSERT INTO stock VALUES (10)");
        var tx = new TransactionTemplate(new DataSourceTransactionManager(db));
        assertThrows(IllegalStateException.class, () -> tx.executeWithoutResult(status -> {
            jdbc.update("UPDATE stock SET qty=qty-1");
            throw new IllegalStateException("reservation failed");
        }));
        assertEquals(10, jdbc.queryForObject("SELECT qty FROM stock", Integer.class));
    }
}
