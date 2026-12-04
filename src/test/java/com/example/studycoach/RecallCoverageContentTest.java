package com.example.studycoach;

import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.NoUniqueBeanDefinitionException;
import org.springframework.beans.factory.UnsatisfiedDependencyException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/** Executable examples for editorial premises, not expert content or performance validation. */
class RecallCoverageContentTest {
    @Test void unmodifiableListCopiesStructureButSharesMutableElements() {
        var source = new ArrayList<StringBuilder>();
        source.add(new StringBuilder("a"));
        var fixed = List.copyOf(source);
        source.add(new StringBuilder("b"));
        source.getFirst().append("!");
        assertEquals(1, fixed.size());
        assertEquals("a!", fixed.getFirst().toString());
        assertSame(source.getFirst(), fixed.getFirst());
        assertThrows(UnsupportedOperationException.class, () -> fixed.add(new StringBuilder("c")));
        assertEquals(2, source.size());
    }

    interface PaymentGateway { boolean charge(int amount); }
    static class PaymentService {
        private final PaymentGateway gateway;
        PaymentService(PaymentGateway gateway) { this.gateway = gateway; }
        String pay(int amount) { return gateway.charge(amount) ? "CONFIRMED" : "DECLINED"; }
    }
    @Test void constructorInjectedDoublesControlFalseAndExceptionWithoutAProviderCall() {
        var calls = new AtomicInteger();
        var amount = new AtomicInteger();
        PaymentGateway decline = value -> { calls.incrementAndGet(); amount.set(value); return false; };
        assertEquals("DECLINED", new PaymentService(decline).pay(250));
        assertEquals(1, calls.get());
        assertEquals(250, amount.get());
        var expected = new IllegalStateException("fake failure");
        PaymentGateway failure = value -> { throw expected; };
        assertSame(expected, assertThrows(IllegalStateException.class, () -> new PaymentService(failure).pay(250)));
        // No HTTP client or actual payment provider is involved in these unit tests.
    }

    static class UnqualifiedService {
        UnqualifiedService(PaymentGateway dependency) {}
    }
    static class QualifiedService {
        final PaymentGateway gateway;
        QualifiedService(@Qualifier("cardGateway") PaymentGateway dependency) { gateway = dependency; }
    }
    @Test void ambiguousSingleConstructorFailsAndQualifierSelectsExplicitCandidate() {
        PaymentGateway card = amount -> true;
        PaymentGateway bank = amount -> false;
        try (var context = new AnnotationConfigApplicationContext()) {
            context.registerBean("cardGateway", PaymentGateway.class, () -> card);
            context.registerBean("bankGateway", PaymentGateway.class, () -> bank);
            context.register(UnqualifiedService.class);
            var failure = assertThrows(UnsatisfiedDependencyException.class, context::refresh);
            Throwable root = failure;
            while (root.getCause() != null) root = root.getCause();
            assertInstanceOf(NoUniqueBeanDefinitionException.class, root);
        }
        try (var context = new AnnotationConfigApplicationContext()) {
            context.registerBean("cardGateway", PaymentGateway.class, () -> card);
            context.registerBean("bankGateway", PaymentGateway.class, () -> bank);
            context.register(QualifiedService.class);
            context.refresh();
            assertSame(card, context.getBean(QualifiedService.class).gateway);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableTransactionManagement(proxyTargetClass = true)
    static class TransactionConfig {
        @Bean DataSource dataSource() { return memoryDatabase("tx"); }
        @Bean JdbcTemplate jdbc(DataSource ds) { return new JdbcTemplate(ds); }
        @Bean PlatformTransactionManager transactionManager(DataSource ds) { return new DataSourceTransactionManager(ds); }
        @Bean TransactionExample transactionExample(JdbcTemplate jdbc) { return new TransactionExample(jdbc); }
    }
    public static class TransactionExample {
        private final JdbcTemplate jdbc;
        public TransactionExample(JdbcTemplate jdbc) { this.jdbc = jdbc; }
        @Transactional public void runtimeFailure() {
            jdbc.update("INSERT INTO ledger VALUES(1)");
            throw new IllegalStateException("runtime");
        }
        @Transactional public void checkedFailure() throws Exception {
            jdbc.update("INSERT INTO ledger VALUES(2)");
            throw new Exception("checked");
        }
    }
    @Test void defaultProxyTransactionRollsBackRuntimeButCommitsCheckedException() {
        try (var context = new AnnotationConfigApplicationContext(TransactionConfig.class)) {
            var jdbc = context.getBean(JdbcTemplate.class);
            jdbc.execute("CREATE TABLE ledger(id INT PRIMARY KEY)");
            var service = context.getBean(TransactionExample.class);
            assertTrue(AopUtils.isAopProxy(service));
            assertThrows(IllegalStateException.class, service::runtimeFailure);
            assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM ledger", Integer.class));
            assertThrows(Exception.class, service::checkedFailure);
            assertEquals(List.of(2), jdbc.queryForList("SELECT id FROM ledger ORDER BY id", Integer.class));
        }
    }

    @Test void aggregateHavingKeepsSixtyPlusSixtyWhileRowFilterLosesIt() {
        var jdbc = new JdbcTemplate(memoryDatabase("having"));
        jdbc.execute("CREATE TABLE orders(customer_id INT,status VARCHAR(10),amount INT NOT NULL)");
        jdbc.execute("INSERT INTO orders VALUES(1,'PAID',60),(1,'PAID',60),(1,'UNPAID',500),(2,'PAID',90),(3,'UNPAID',200),(4,'PAID',100)");
        var expected = jdbc.queryForList("SELECT customer_id FROM orders WHERE status='PAID' GROUP BY customer_id HAVING SUM(amount)>=100 ORDER BY customer_id", Integer.class);
        assertEquals(List.of(1,4), expected);
        assertEquals(120L, jdbc.queryForObject("SELECT SUM(amount) FROM orders WHERE customer_id=1 AND status='PAID'", Long.class));
        assertEquals(List.of(4), jdbc.queryForList("SELECT customer_id FROM orders WHERE status='PAID' AND amount>=100 GROUP BY customer_id HAVING SUM(amount)>=100 ORDER BY customer_id", Integer.class));
    }

    @Test void addingCompositeIndexKeepsQueryResultsButDoesNotMeasurePostgresEfficiency() {
        var jdbc = new JdbcTemplate(memoryDatabase("index"));
        jdbc.execute("CREATE TABLE orders(id INT PRIMARY KEY,customer_id INT,created_at TIMESTAMP)");
        jdbc.execute("INSERT INTO orders VALUES(1,7,TIMESTAMP '2025-01-01 00:00:00'),(2,7,TIMESTAMP '2025-02-01 00:00:00'),(3,9,TIMESTAMP '2025-03-01 00:00:00')");
        String a = "SELECT id FROM orders WHERE customer_id=7 AND created_at>=TIMESTAMP '2025-01-15 00:00:00' ORDER BY created_at";
        String b = "SELECT id FROM orders WHERE created_at>=TIMESTAMP '2025-01-15 00:00:00' ORDER BY created_at";
        var beforeA = jdbc.queryForList(a, Integer.class);
        var beforeB = jdbc.queryForList(b, Integer.class);
        jdbc.execute("CREATE INDEX orders_customer_created ON orders(customer_id,created_at)");
        assertEquals(List.of(2), beforeA);
        assertEquals(List.of(2,3), beforeB);
        assertEquals(beforeA, jdbc.queryForList(a, Integer.class));
        assertEquals(beforeB, jdbc.queryForList(b, Integer.class));
        // H2 result equivalence is not PostgreSQL EXPLAIN/ANALYZE or a speed guarantee.
    }

    private static DataSource memoryDatabase(String purpose) {
        return new SimpleDriverDataSource(new org.h2.Driver(), "jdbc:h2:mem:coverage-" + purpose + "-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
    }
}
