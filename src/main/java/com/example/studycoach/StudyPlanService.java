package com.example.studycoach;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Creates a read-only, deterministic plan: due reviews first, then unseen questions from weaker topics. */
@Service
public class StudyPlanService {
    private final JdbcTemplate jdbc;

    public StudyPlanService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public StudyPlan build(int limit) {
        List<TopicStats> topics = jdbc.query("""
                SELECT t.id, t.title,
                       (SELECT COUNT(*) FROM attempts a JOIN questions q ON q.id = a.question_id
                         WHERE q.topic_id = t.id) AS total,
                       (SELECT COUNT(*) FROM attempts a JOIN questions q ON q.id = a.question_id
                         WHERE q.topic_id = t.id AND NOT a.is_correct) AS wrong
                  FROM topics t ORDER BY t.id
                """, (rs, row) -> new TopicStats(rs.getLong("id"), rs.getString("title"),
                rs.getLong("total"), rs.getLong("wrong")));
        Map<Long, TopicStats> byId = topics.stream().collect(Collectors.toMap(TopicStats::id, Function.identity()));
        List<Candidate> candidates = jdbc.query("""
                SELECT q.id, q.topic_id, t.title, q.prompt, r.next_review_at,
                       CASE WHEN r.next_review_at <= CURRENT_TIMESTAMP THEN 1 ELSE 0 END AS due
                  FROM questions q
                  JOIN topics t ON t.id = q.topic_id
                  LEFT JOIN review_schedules r ON r.question_id = q.id
                 WHERE (r.next_review_at <= CURRENT_TIMESTAMP
                    OR NOT EXISTS (SELECT 1 FROM attempts a WHERE a.question_id = q.id))
                   AND EXISTS (SELECT 1 FROM question_meta m WHERE m.question_id = q.id AND m.track = 'PRACTICE')
                """, (rs, row) -> new Candidate(rs.getLong("id"), rs.getLong("topic_id"),
                rs.getString("title"), rs.getString("prompt"), rs.getInt("due") == 1,
                rs.getTimestamp("next_review_at") == null ? null : rs.getTimestamp("next_review_at").toLocalDateTime()));
        candidates.sort((a, b) -> {
            if (a.due() != b.due()) return a.due() ? -1 : 1;
            if (a.due()) {
                int dateOrder = Comparator.nullsFirst(Comparator.<LocalDateTime>naturalOrder()).compare(a.nextReviewAt(), b.nextReviewAt());
                if (dateOrder != 0) return dateOrder;
            } else {
                int weakness = Double.compare(byId.get(b.topicId()).wrongRate(), byId.get(a.topicId()).wrongRate());
                if (weakness != 0) return weakness;
            }
            return Long.compare(a.questionId(), b.questionId());
        });
        List<PlanItem> items = candidates.stream().limit(limit).map(c -> {
            TopicStats stats = byId.get(c.topicId());
            String why = c.due() ? "예정된 복습일이 지났습니다."
                    : stats.total() == 0 ? "아직 풀지 않은 주제의 첫 문제입니다."
                    : "이 주제의 오답 " + stats.wrong() + "/" + stats.total() + "회, 아직 풀지 않은 문제입니다.";
            return new PlanItem(c.questionId(), c.topicId(), c.topicTitle(), c.prompt(),
                    c.due() ? "REVIEW" : "NEW", why);
        }).toList();
        return new StudyPlan(items, topics, candidates.size());
    }

    public record TopicStats(long id, String title, long total, long wrong) {
        public double wrongRate() {
            return total == 0 ? 0 : (double) wrong / total;
        }
    }
    public record PlanItem(long questionId, long topicId, String topicTitle,
                           String prompt, String category, String why) {}
    public record StudyPlan(List<PlanItem> items, List<TopicStats> topicStats, int totalAvailable) {}
    private record Candidate(long questionId, long topicId, String topicTitle, String prompt,
                             boolean due, LocalDateTime nextReviewAt) {}
}
