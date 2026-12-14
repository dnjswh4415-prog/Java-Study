package com.example.springcourse;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import java.nio.file.Path;
import java.util.function.LongFunction;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:rename-diagnosis;DB_CLOSE_DELAY=-1",
        "spring.jpa.open-in-view=false"
})
@Import(RenameDiagnosisTest.Config.class)
class RenameDiagnosisTest {
    record Result(String name, boolean managed) {}
    record Evidence(String returned, String stored, boolean managed) {}

    @TestConfiguration
    static class Config {
        @Bean RenameProbe renameProbe(ItemRepository repo, EntityManager em) {
            return new RenameProbe(repo, em);
        }
    }

    static class RenameProbe {
        private final ItemRepository repo;
        private final EntityManager em;

        RenameProbe(ItemRepository repo, EntityManager em) {
            this.repo = repo;
            this.em = em;
        }

        public Result outside(long id) {
            Item item = repo.findById(id).orElseThrow();
            item.rename("Book");
            return new Result(item.getName(), em.contains(item));
        }

        public Result flushOnly(long id) {
            Result result = outside(id);
            repo.flush();
            return result;
        }

        public Result internal(long id) {
            return this.boundary(id);
        }

        @Transactional
        public Result boundary(long id) {
            return outside(id);
        }
    }

    @Autowired RenameProbe probe;
    @Autowired ItemService service;
    @Autowired JdbcTemplate jdbc;

    private Evidence inspect(LongFunction<Result> call) {
        long id = service.create("Pen", 2).id();
        Result result = call.apply(id);
        String stored = jdbc.queryForObject("SELECT name FROM course_items WHERE id=?", String.class, id);
        return new Evidence(result.name(), stored, result.managed());
    }

    @Test void compareReturnedValueAndIndependentReadAfterProxyReturns() throws Exception {
        var mapper = new ObjectMapper();
        var actual = mapper.createObjectNode();
        actual.set("outside", mapper.valueToTree(inspect(probe::outside)));
        actual.set("flushOnly", mapper.valueToTree(inspect(probe::flushOnly)));
        actual.set("internal", mapper.valueToTree(inspect(probe::internal)));
        actual.set("boundary", mapper.valueToTree(inspect(probe::boundary)));
        assertEquals(mapper.readTree(Path.of("../../frontend/src/renameEvidence.json").toFile()), actual);
    }
}
