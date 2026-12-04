package com.example.studycoach.v8;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Explainable, rule-based learning suggestions; never call this a trained AI model. */
@RestController
@RequestMapping("/api/v8")
public class ExperienceController {
    private final JdbcTemplate jdbc;

    public ExperienceController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @GetMapping("/insights")
    public Insights insights() {
        List<TopicRow> topics = jdbc.query("""
                SELECT t.id, t.title,
                       (SELECT COUNT(*) FROM attempts a JOIN questions q ON q.id = a.question_id
                        WHERE q.topic_id = t.id) AS attempts,
                       (SELECT COUNT(*) FROM attempts a JOIN questions q ON q.id = a.question_id
                        WHERE q.topic_id = t.id AND a.is_correct) AS correct,
                       (SELECT COUNT(*) FROM review_schedules r JOIN questions q ON q.id = r.question_id
                        WHERE q.topic_id = t.id AND r.next_review_at <= CURRENT_TIMESTAMP) AS due
                  FROM topics t ORDER BY t.id
                """, (rs, i) -> new TopicRow(rs.getLong("id"), rs.getString("title"),
                rs.getInt("attempts"), rs.getInt("correct"), rs.getInt("due")));
        Map<Long, int[]> recent = new HashMap<>();
        jdbc.query("""
                SELECT topic_id, is_correct, rn FROM (
                  SELECT q.topic_id, a.is_correct,
                         ROW_NUMBER() OVER(PARTITION BY q.topic_id ORDER BY a.id DESC) AS rn
                    FROM attempts a JOIN questions q ON q.id = a.question_id
                ) recent WHERE rn <= 20
                """, rs -> {
            int[] counts = recent.computeIfAbsent(rs.getLong("topic_id"), k -> new int[4]);
            int offset = rs.getInt("rn") <= 10 ? 0 : 2;
            counts[offset]++;
            if (rs.getBoolean("is_correct")) counts[offset + 1]++;
        });
        List<TopicInsight> result = new ArrayList<>();
        for (TopicRow t : topics) {
            int[] c = recent.getOrDefault(t.id(), new int[4]);
            String action, reason;
            if (t.due() > 0) {
                action = "REVIEW_DUE";
                reason = "예정일이 지난 복습 문제 " + t.due() + "개를 먼저 풀어보세요.";
            } else if (c[0] >= 3 && c[1] * 100 < c[0] * 60) {
                action = "PRACTICE";
                reason = "최근 " + c[0] + "회 중 정답 " + c[1] + "회여서 이 주제를 다시 연습해 보세요.";
            } else if (c[0] >= 3 && c[2] >= 3 && c[1] * c[2] < c[3] * c[0]) {
                action = "RECHECK";
                reason = "최근 " + c[0] + "회 정답 비율이 그 이전 " + c[2] + "회보다 낮아졌습니다.";
            } else if (t.attempts() == 0) {
                action = "START";
                reason = "풀이 기록이 없어서 이 주제의 첫 문제부터 시작해 보세요.";
            } else {
                action = "CONTINUE";
                reason = "현재 기한이 지난 복습 문제가 없습니다. 기록을 더 쌓으며 학습하세요.";
            }
            result.add(new TopicInsight(t.id(), t.title(), t.attempts(), t.correct(), t.due(),
                    c[0], c[1], c[2], c[3], action, reason));
        }
        result.sort(Comparator.comparingInt((TopicInsight item) -> priority(item.action()))
                .thenComparingLong(TopicInsight::topicId));
        CodeCounts grades = jdbc.queryForObject("""
                SELECT COUNT(*) AS total,
                       COALESCE(SUM(CASE WHEN is_correct THEN 1 ELSE 0 END), 0) AS correct
                  FROM code_submissions
                """, (rs, i) -> new CodeCounts(rs.getInt("total"), rs.getInt("correct")));
        Long focusMinutes = jdbc.queryForObject("""
                SELECT COALESCE(SUM(focus_minutes), 0) FROM focus_sessions
                 WHERE state = 'COMPLETED' AND completed_at_ms >= ?
                """, Long.class, Instant.now().minus(7, ChronoUnit.DAYS).toEpochMilli());
        Integer interviews = jdbc.queryForObject("SELECT COUNT(*) FROM interview_sessions WHERE status = 'COMPLETED'", Integer.class);
        return new Insights(result, grades.total(), grades.correct(),
                focusMinutes == null ? 0 : focusMinutes, interviews == null ? 0 : interviews,
                "학습 이력에 근거한 규칙 기반 제안입니다. 점수·완료 시간이 실제 실력이나 집중을 증명하지는 않습니다.");
    }

    private static int priority(String action) {
        return switch (action) {
            case "REVIEW_DUE" -> 0;
            case "PRACTICE" -> 1;
            case "RECHECK" -> 2;
            case "START" -> 3;
            default -> 4;
        };
    }
    private record TopicRow(long id, String title, int attempts, int correct, int due) {}
    private record CodeCounts(int total, int correct) {}
    public record TopicInsight(long topicId, String topicTitle, int totalAttempts, int correctAttempts,
                               int dueReviews, int recentAttempts, int recentCorrect,
                               int previousAttempts, int previousCorrect, String action, String reason) {}
    public record Insights(List<TopicInsight> topics, int codeSubmissions, int correctCodeSubmissions,
                           long plannedFocusMinutesLast7Days, int completedInterviews, String caveat) {}
}
