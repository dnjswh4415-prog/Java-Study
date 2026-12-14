package com.example.springcourse;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.aop.support.AopUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:springcourse-rollback;DB_CLOSE_DELAY=-1")
@Import(RollbackLabTest.ProbeConfig.class)
class RollbackLabTest {
    @Autowired ItemService service;
    @Autowired ItemRepository repository;
    @Autowired JdbcTemplate jdbc;
    @Autowired TxProbe probe;
    @MockitoBean ReservationAudit audit;
    @Test void failureRollsBackManagedEntityChange(){
        long id=service.create("rollback",5).id();
        assertTrue(AopUtils.isAopProxy(service));
        doAnswer(invocation->{
            repository.flush(); // force the UPDATE before the injected failure
            assertEquals(3,jdbc.queryForObject("SELECT quantity FROM course_items WHERE id=?",Integer.class,id));
            throw new IllegalStateException("simulated audit failure");
        }).when(audit).record(id,2);
        assertThrows(IllegalStateException.class,()->service.reserve(id,2));
        assertEquals(5,repository.findById(id).orElseThrow().getQuantity());
        assertEquals(5,jdbc.queryForObject("SELECT quantity FROM course_items WHERE id=?",Integer.class,id));
    }
    @Test void defaultProxyDoesNotInterceptSelfInvocation(){
        assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
        assertTrue(probe.inside());
        assertFalse(probe.self());
    }
    record Observation(String stage, boolean active, Integer managedQuantity, int jdbc) {}

    private Observation observe(String stage, long id, Item item) {
        return new Observation(stage, TransactionSynchronizationManager.isActualTransactionActive(),
                item == null ? null : item.getQuantity(),
                jdbc.queryForObject("SELECT quantity FROM course_items WHERE id=?", Integer.class, id));
    }

    private List<Observation> reserveWithProbe(boolean fail) {
        long id = service.create("trace", 5).id();
        List<Observation> events = new ArrayList<>();
        events.add(observe("before", id, null));
        doAnswer(call -> {
            Item item = repository.findById(id).orElseThrow();
            events.add(observe("changed", id, item));
            repository.flush();
            events.add(observe("flushed", id, item));
            if (fail) throw new IllegalStateException("audit failed");
            return null;
        }).when(audit).record(id, 2);
        if (fail) {
            var error = assertThrows(IllegalStateException.class, () -> service.reserve(id, 2));
            assertEquals("audit failed", error.getMessage());
        } else {
            service.reserve(id, 2);
        }
        events.add(observe(fail ? "rolledBack" : "committed", id, null));
        return events;
    }

    @Test void replayMatchesSpringProxyAndH2Observations() throws Exception {
        var mapper = new ObjectMapper();
        var expected = mapper.readTree(Path.of("../../frontend/src/reservationTrace.json").toFile());
        var actual = mapper.createObjectNode();
        actual.put("proxy", AopUtils.isAopProxy(service));
        actual.put("external", probe.inside());
        actual.put("self", probe.self());
        actual.set("commit", mapper.valueToTree(reserveWithProbe(false)));
        actual.set("rollback", mapper.valueToTree(reserveWithProbe(true)));
        assertEquals(expected, actual);
    }

    @TestConfiguration static class ProbeConfig {
        @Bean TxProbe txProbe(){return new TxProbe();}
    }
    static class TxProbe {
        @Transactional public boolean inside(){return TransactionSynchronizationManager.isActualTransactionActive();}
        public boolean self(){return inside();}
    }
}
