package com.example.studycoach.focus;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/** Local, single-process timer. Elapsed wall time is not proof that the learner stayed focused. */
@Service
public class FocusService {
    private final JdbcTemplate jdbc;
    private final Clock clock;

    @Autowired
    public FocusService(JdbcTemplate jdbc) {
        this(jdbc, Clock.systemUTC());
    }

    // Package-private for deterministic transition tests.
    FocusService(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public synchronized Session current() {
        List<Row> active = jdbc.query("""
                SELECT id, goal, focus_minutes, break_minutes, state, started_at_ms,
                       deadline_ms, remaining_ms, completed_at_ms
                  FROM focus_sessions WHERE state IN ('FOCUS', 'PAUSED', 'BREAK')
                  ORDER BY id DESC LIMIT 1
                """, this::read);
        if (active.isEmpty()) return null;
        Row row = advance(active.getFirst(), clock.millis());
        return row.terminal() ? null : view(row, clock.millis());
    }

    public synchronized Session start(String goal, int focusMinutes, int breakMinutes) {
        if (current() != null) throw conflict("진행 중인 집중 세션을 먼저 종료하세요.");
        long now = clock.millis();
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO focus_sessions
                      (goal, focus_minutes, break_minutes, state, started_at_ms,
                       deadline_ms, remaining_ms)
                    VALUES (?, ?, ?, 'FOCUS', ?, ?, 0)
                    """, new String[]{"ID"});
            ps.setString(1, goal.strip());
            ps.setInt(2, focusMinutes);
            ps.setInt(3, breakMinutes);
            ps.setLong(4, now);
            ps.setLong(5, now + focusMinutes * 60_000L);
            return ps;
        }, keys);
        if (keys.getKey() == null) throw new IllegalStateException("집중 기록이 생성되지 않았습니다.");
        return view(load(keys.getKey().longValue()), now);
    }

    public synchronized Session act(long id, Action action) {
        long now = clock.millis();
        Row row = advance(load(id), now);
        if (row.terminal()) throw conflict("이미 종료된 세션입니다.");
        switch (action) {
            case PAUSE -> {
                if (!row.state().equals("FOCUS")) throw conflict("집중 중에만 일시정지할 수 있습니다.");
                long left = Math.max(0, row.deadlineMs() - now);
                jdbc.update("UPDATE focus_sessions SET state = 'PAUSED', deadline_ms = 0, remaining_ms = ? WHERE id = ?",
                        left, id);
            }
            case RESUME -> {
                if (!row.state().equals("PAUSED")) throw conflict("일시정지한 세션만 재개할 수 있습니다.");
                jdbc.update("UPDATE focus_sessions SET state = 'FOCUS', deadline_ms = ?, remaining_ms = 0 WHERE id = ?",
                        now + row.remainingMs(), id);
            }
            case SKIP_BREAK -> {
                if (!row.state().equals("BREAK")) throw conflict("휴식 중에만 건너뛸 수 있습니다.");
                jdbc.update("UPDATE focus_sessions SET state = 'COMPLETED', deadline_ms = 0, completed_at_ms = ? WHERE id = ?",
                        now, id);
            }
            case STOP -> jdbc.update("UPDATE focus_sessions SET state = 'CANCELLED', deadline_ms = 0, completed_at_ms = ? WHERE id = ?",
                    now, id);
        }
        return view(load(id), now);
    }

    public synchronized List<Session> history(int limit) {
        current(); // settle an expired timer before displaying the history
        long now = clock.millis();
        return jdbc.query("""
                SELECT id, goal, focus_minutes, break_minutes, state, started_at_ms,
                       deadline_ms, remaining_ms, completed_at_ms
                  FROM focus_sessions ORDER BY id DESC LIMIT ?
                """, (rs, i) -> view(read(rs, i), now), limit);
    }

    public synchronized Stats stats() {
        current();
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = Instant.ofEpochMilli(clock.millis()).atZone(zone).toLocalDate();
        long todayStart = today.atStartOfDay(zone).toInstant().toEpochMilli();
        long weekStart = today.minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli();
        List<StatRow> rows = jdbc.query("""
                SELECT focus_minutes, completed_at_ms
                  FROM focus_sessions
                 WHERE state = 'COMPLETED' AND completed_at_ms >= ?
                """, (rs, i) -> new StatRow(rs.getInt(1), rs.getLong(2)), weekStart);
        int todayCount = 0, todayMinutes = 0, weekCount = 0, weekMinutes = 0;
        for (StatRow row : rows) {
            weekCount++;
            weekMinutes += row.minutes();
            if (row.completedAtMs() >= todayStart) {
                todayCount++;
                todayMinutes += row.minutes();
            }
        }
        return new Stats(todayCount, todayMinutes, weekCount, weekMinutes);
    }

    private Row advance(Row row, long now) {
        if (row.state().equals("FOCUS") && now >= row.deadlineMs()) {
            long breakDeadline = row.deadlineMs() + row.breakMinutes() * 60_000L;
            if (now >= breakDeadline) {
                complete(row.id(), breakDeadline);
            } else {
                jdbc.update("UPDATE focus_sessions SET state = 'BREAK', deadline_ms = ?, remaining_ms = 0 WHERE id = ?",
                        breakDeadline, row.id());
            }
            return load(row.id());
        }
        if (row.state().equals("BREAK") && now >= row.deadlineMs()) {
            complete(row.id(), row.deadlineMs());
            return load(row.id());
        }
        return row;
    }

    private void complete(long id, long at) {
        jdbc.update("UPDATE focus_sessions SET state = 'COMPLETED', deadline_ms = 0, completed_at_ms = ? WHERE id = ?", at, id);
    }

    private Row load(long id) {
        List<Row> rows = jdbc.query("""
                SELECT id, goal, focus_minutes, break_minutes, state, started_at_ms,
                       deadline_ms, remaining_ms, completed_at_ms
                  FROM focus_sessions WHERE id = ?
                """, this::read, id);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "집중 기록이 없습니다.");
        return rows.getFirst();
    }

    private Row read(ResultSet rs, int index) throws SQLException {
        long completed = rs.getLong("completed_at_ms");
        boolean noCompletionTime = rs.wasNull();
        return new Row(rs.getLong("id"), rs.getString("goal"), rs.getInt("focus_minutes"),
                rs.getInt("break_minutes"), rs.getString("state"), rs.getLong("started_at_ms"),
                rs.getLong("deadline_ms"), rs.getLong("remaining_ms"), noCompletionTime ? null : completed);
    }

    private Session view(Row row, long now) {
        long remaining = switch (row.state()) {
            case "FOCUS", "BREAK" -> Math.max(0, (row.deadlineMs() - now + 999) / 1000);
            case "PAUSED" -> Math.max(0, (row.remainingMs() + 999) / 1000);
            default -> 0;
        };
        return new Session(row.id(), row.goal(), row.focusMinutes(), row.breakMinutes(),
                row.state(), row.startedAtMs(), row.deadlineMs() == 0 ? null : row.deadlineMs(),
                remaining, row.completedAtMs());
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    public enum Action { PAUSE, RESUME, SKIP_BREAK, STOP }
    public record Session(long id, String goal, int focusMinutes, int breakMinutes, String state,
                          long startedAtMs, Long deadlineAtMs, long remainingSeconds, Long completedAtMs) {}
    public record Stats(int completedToday, int plannedFocusMinutesToday,
                        int completedLast7Days, int plannedFocusMinutesLast7Days) {}
    private record StatRow(int minutes, long completedAtMs) {}
    private record Row(long id, String goal, int focusMinutes, int breakMinutes, String state,
                       long startedAtMs, long deadlineMs, long remainingMs, Long completedAtMs) {
        boolean terminal() { return state.equals("COMPLETED") || state.equals("CANCELLED"); }
    }
}
