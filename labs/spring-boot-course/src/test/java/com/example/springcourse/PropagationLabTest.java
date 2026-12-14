package com.example.springcourse;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.UnexpectedRollbackException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:propagation-lab;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=3000")
@Import(PropagationLabTest.Config.class)
class PropagationLabTest {
    @TestConfiguration
    static class Config {
        @Bean Writer writer() { return new Writer(); }
        @Bean Checkout checkout(Writer writer) { return new Checkout(writer); }
    }

    enum Mode { REQUIRED, REQUIRES_NEW, SELF }
    static class AllocationFailure extends RuntimeException {}
    record Evidence(boolean sameResource, int innerAfterWrite, int innerAtCatch,
                    boolean rollbackOnly, String outcome, int finalOuter, int finalInner) {}

    static class Probe {
        final JdbcTemplate jdbc;
        final long outer, inner;
        Object outerResource;
        boolean sameResource, rollbackOnly;
        int innerAfterWrite, innerAtCatch;

        Probe(JdbcTemplate jdbc, long outer, long inner) {
            this.jdbc=jdbc;
            this.outer=outer;
            this.inner=inner;
        }
        Object resource() {
            DataSource ds=jdbc.getDataSource();
            assertNotNull(ds);
            var resource=TransactionSynchronizationManager.getResource(ds);
            assertNotNull(resource);
            return resource;
        }
        int quantity(long id) {
            return jdbc.queryForObject("SELECT quantity FROM course_items WHERE id=?",Integer.class,id);
        }
        void deduct(long id) {
            assertEquals(1,jdbc.update("UPDATE course_items SET quantity=quantity-1 WHERE id=?",id));
        }
    }

    static class Writer {
        @Transactional
        public void required(Probe p) { failAfterWrite(p); }

        @Transactional(propagation=Propagation.REQUIRES_NEW)
        public void independent(Probe p) { failAfterWrite(p); }

        public void internal(Probe p) { this.independent(p); }

        private void failAfterWrite(Probe p) {
            p.sameResource=p.outerResource==p.resource();
            p.deduct(p.inner);
            p.innerAfterWrite=p.quantity(p.inner);
            throw new AllocationFailure();
        }
    }

    static class Checkout {
        private final Writer writer;
        Checkout(Writer writer) { this.writer=writer; }

        @Transactional
        public void run(Mode mode, Probe p) {
            p.deduct(p.outer);
            p.outerResource=p.resource();
            try {
                switch(mode) {
                    case REQUIRED -> writer.required(p);
                    case REQUIRES_NEW -> writer.independent(p);
                    case SELF -> writer.internal(p);
                }
            } catch (AllocationFailure caught) {
                p.innerAtCatch=p.quantity(p.inner);
                p.rollbackOnly=TransactionAspectSupport.currentTransactionStatus().isRollbackOnly();
            }
        }
    }

    @Autowired Checkout checkout;
    @Autowired Writer writer;
    @Autowired JdbcTemplate jdbc;
    @Autowired ItemRepository items;

    @Test void compareTransactionsWithTheDisplayedEvidence() throws Exception {
        assertTrue(AopUtils.isAopProxy(checkout));
        assertTrue(AopUtils.isAopProxy(writer));
        var results=new LinkedHashMap<Mode,Evidence>();
        for (Mode mode:Mode.values()) {
            long outer=items.saveAndFlush(new Item("outer",5)).getId();
            long inner=items.saveAndFlush(new Item("inner",5)).getId();
            var p=new Probe(jdbc,outer,inner);
            String outcome="return";
            try {
                checkout.run(mode,p);
            } catch (UnexpectedRollbackException expected) {
                outcome=expected.getClass().getSimpleName();
            }
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            results.put(mode,new Evidence(p.sameResource,p.innerAfterWrite,p.innerAtCatch,p.rollbackOnly,
                    outcome,p.quantity(outer),p.quantity(inner)));
        }
        var mapper=new ObjectMapper();
        var display=mapper.readTree(Path.of("../../frontend/src/propagationEvidence.json").toFile());
        assertEquals(display,mapper.valueToTree(results));
    }
}
