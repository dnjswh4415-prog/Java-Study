package com.example.studycoach.focus;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FocusServiceTest {
    private MutableClock clock;
    private FocusService service;
    private JdbcTemplate jdbc;

    @BeforeEach
    void setup() {
        var ds = new DriverManagerDataSource("jdbc:h2:mem:focus-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        new ResourceDatabasePopulator(new ClassPathResource("schema.sql")).execute(ds);
        jdbc = new JdbcTemplate(ds);
        clock = new MutableClock(1_800_000_000_000L);
        service = new FocusService(jdbc, clock);
    }

    @Test
    void pauseResumesWithoutCountingPausedTimeAndTransitionsThroughBreak() {
        var started = service.start("SQL 집계 연습", 5, 2);
        assertEquals("FOCUS", started.state());
        assertEquals(300, started.remainingSeconds());
        assertThrows(ResponseStatusException.class, () -> service.start("동시 시작", 5, 1));

        clock.advanceMinutes(2);
        var paused = service.act(started.id(), FocusService.Action.PAUSE);
        assertEquals("PAUSED", paused.state());
        assertEquals(180, paused.remainingSeconds());
        clock.advanceMinutes(10);
        assertEquals(180, service.current().remainingSeconds());
        assertEquals("FOCUS", service.act(started.id(), FocusService.Action.RESUME).state());

        clock.advanceMinutes(3);
        assertEquals("BREAK", service.current().state());
        assertEquals(120, service.current().remainingSeconds());
        clock.advanceMinutes(2);
        assertNull(service.current());
        assertEquals("COMPLETED", service.history(10).getFirst().state());
        assertEquals(5, service.stats().plannedFocusMinutesToday());
        assertEquals(1, service.stats().completedToday());
        assertThrows(ResponseStatusException.class, () -> service.act(started.id(), FocusService.Action.RESUME));
    }

    @Test
    void expirySurvivesRestartAndCancelledSessionIsNotCounted() {
        long id = service.start("Java 반복 연습", 5, 1).id();
        clock.advanceMinutes(7);
        var restarted = new FocusService(jdbc, clock);
        assertNull(restarted.current());
        assertEquals("COMPLETED", restarted.history(10).getFirst().state());
        assertEquals(1, restarted.stats().completedLast7Days());

        var next = restarted.start("문제 복습", 5, 1);
        assertEquals("CANCELLED", restarted.act(next.id(), FocusService.Action.STOP).state());
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM focus_sessions", Integer.class));
        assertEquals(1, restarted.stats().completedToday());
        assertEquals(id, restarted.history(10).get(1).id());
    }

    @Test
    void breakCanBeSkippedButNotPaused() {
        var started = service.start("스프링 테스트", 5, 1);
        clock.advanceMinutes(5);
        assertEquals("BREAK", service.current().state());
        assertThrows(ResponseStatusException.class, () -> service.act(started.id(), FocusService.Action.PAUSE));
        assertEquals("COMPLETED", service.act(started.id(), FocusService.Action.SKIP_BREAK).state());
        assertNull(service.current());
    }

    private static final class MutableClock extends Clock {
        private long now;
        MutableClock(long now) { this.now = now; }
        void advanceMinutes(long minutes) { now += minutes * 60_000L; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return Clock.fixed(instant(), zone); }
        @Override public Instant instant() { return Instant.ofEpochMilli(now); }
    }
}
