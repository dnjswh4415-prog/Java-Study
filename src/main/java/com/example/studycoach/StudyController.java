package com.example.studycoach;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api")
public class StudyController {
    private final JdbcTemplate jdbc;
    private final StudyPlanService planner;

    public StudyController(JdbcTemplate jdbc, StudyPlanService planner) {
        this.jdbc = jdbc;
        this.planner = planner;
    }

    @GetMapping("/topics")
    public List<Topic> topics() {
        return jdbc.query("SELECT id, title, description FROM topics ORDER BY id",
                (rs, row) -> new Topic(rs.getLong("id"), rs.getString("title"), rs.getString("description")));
    }

    @GetMapping("/topics/{topicId}/next")
    public Question next(@PathVariable long topicId) {
        if (topicId < 1 || jdbc.queryForObject("SELECT COUNT(*) FROM topics WHERE id = ?", Integer.class, topicId) == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "학습 주제를 찾을 수 없습니다.");
        }
        List<Question> questions = jdbc.query("""
                SELECT q.id, q.topic_id, q.prompt, q.option_a, q.option_b, q.option_c, q.option_d
                  FROM questions q
                  LEFT JOIN review_schedules r ON r.question_id = q.id
                 WHERE q.topic_id = ?
                   AND EXISTS (SELECT 1 FROM question_meta m WHERE m.question_id = q.id AND m.track = 'PRACTICE')
                   AND (r.next_review_at <= CURRENT_TIMESTAMP OR NOT EXISTS
                       (SELECT 1 FROM attempts a WHERE a.question_id = q.id))
                 ORDER BY CASE WHEN r.next_review_at <= CURRENT_TIMESTAMP THEN 0 ELSE 1 END,
                          r.next_review_at, q.id
                 LIMIT 1
                """, (rs, row) -> question(rs.getLong("id"), rs.getLong("topic_id"), rs.getString("prompt"),
                rs.getString("option_a"), rs.getString("option_b"), rs.getString("option_c"),
                rs.getString("option_d")), topicId);
        if (questions.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "현재 풀 수 있는 새 문제나 기한이 된 복습이 없습니다.");
        }
        return questions.getFirst();
    }

    @GetMapping("/questions/{questionId}")
    public Question questionById(@PathVariable long questionId) {
        List<Question> questions = jdbc.query("""
                SELECT id, topic_id, prompt, option_a, option_b, option_c, option_d
                  FROM questions WHERE id = ? AND id IN
                      (SELECT question_id FROM question_meta WHERE track = 'PRACTICE')
                """, (rs, row) -> question(rs.getLong("id"), rs.getLong("topic_id"), rs.getString("prompt"),
                rs.getString("option_a"), rs.getString("option_b"), rs.getString("option_c"),
                rs.getString("option_d")), questionId);
        if (questions.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "문제를 찾을 수 없습니다.");
        return questions.getFirst();
    }

    @GetMapping("/study-plan")
    public StudyPlanService.StudyPlan studyPlan(@RequestParam(defaultValue = "5") int limit) {
        if (limit < 1 || limit > 20) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "계획의 문제 수는 1~20개여야 합니다.");
        }
        return planner.build(limit);
    }

    @GetMapping("/reviews/due")
    public List<ReviewQuestion> dueReviews() {
        return jdbc.query("""
                SELECT q.id, q.topic_id, t.title, q.prompt, q.option_a, q.option_b, q.option_c, q.option_d,
                       r.next_review_at
                  FROM review_schedules r
                  JOIN questions q ON q.id = r.question_id
                  JOIN topics t ON t.id = q.topic_id
                 WHERE r.next_review_at <= CURRENT_TIMESTAMP
                   AND EXISTS (SELECT 1 FROM question_meta m WHERE m.question_id = q.id AND m.track = 'PRACTICE')
                 ORDER BY r.next_review_at, q.id
                """, (rs, row) -> new ReviewQuestion(
                question(rs.getLong("id"), rs.getLong("topic_id"), rs.getString("prompt"),
                        rs.getString("option_a"), rs.getString("option_b"), rs.getString("option_c"),
                        rs.getString("option_d")),
                rs.getString("title"), rs.getTimestamp("next_review_at").toLocalDateTime().toString()));
    }

    @PostMapping("/attempts")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public AnswerResult submit(@Valid @RequestBody AnswerRequest request) {
        List<AnswerKey> keys = jdbc.query("""
                SELECT correct_choice, explanation FROM questions WHERE id = ?
                   AND id IN (SELECT question_id FROM question_meta WHERE track = 'PRACTICE')
                """, (rs, row) -> new AnswerKey(rs.getInt("correct_choice"), rs.getString("explanation")),
                request.questionId());
        if (keys.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "문제를 찾을 수 없습니다.");
        }
        AnswerKey key = keys.getFirst();
        boolean correct = request.choice().equals(key.correctChoice());
        String reason = request.reason() == null || request.reason().isBlank() ? null : request.reason().trim();
        KeyHolder keysForAttempt = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO attempts(question_id, selected_choice, is_correct, learner_reason) VALUES (?, ?, ?, ?)",
                    new String[]{"ID"});
            statement.setLong(1, request.questionId());
            statement.setInt(2, request.choice());
            statement.setBoolean(3, correct);
            statement.setString(4, reason);
            return statement;
        }, keysForAttempt);
        long attemptId = keysForAttempt.getKey().longValue();
        List<Integer> streaks = jdbc.query("SELECT streak FROM review_schedules WHERE question_id = ?",
                (rs, row) -> rs.getInt("streak"), request.questionId());
        int previousStreak = streaks.isEmpty() ? 0 : streaks.getFirst();
        ReviewPlanner.ReviewPlan plan = ReviewPlanner.plan(correct, previousStreak);
        LocalDateTime nextReviewAt = LocalDateTime.now().plusDays(plan.intervalDays());
        jdbc.update("""
                MERGE INTO review_schedules (question_id, streak, next_review_at, updated_at)
                KEY (question_id) VALUES (?, ?, ?, CURRENT_TIMESTAMP)
                """, request.questionId(), plan.streak(), Timestamp.valueOf(nextReviewAt));
        Progress progress = progress();
        return new AnswerResult(correct, key.correctChoice(), key.explanation(),
                progress.total(), progress.correct(), plan.intervalDays(), nextReviewAt.toString(), attemptId);
    }

    @GetMapping("/progress")
    public Progress progress() {
        List<TopicProgress> byTopic = jdbc.query("""
                SELECT t.id, t.title,
                       (SELECT COUNT(*) FROM attempts a JOIN questions q ON q.id = a.question_id
                         WHERE q.topic_id = t.id) AS total,
                       (SELECT COUNT(*) FROM attempts a JOIN questions q ON q.id = a.question_id
                         WHERE q.topic_id = t.id AND a.is_correct) AS correct,
                       (SELECT COUNT(*) FROM review_schedules r JOIN questions q ON q.id = r.question_id
                         WHERE q.topic_id = t.id AND r.next_review_at <= CURRENT_TIMESTAMP) AS due
                  FROM topics t ORDER BY t.id
                """, (rs, row) -> new TopicProgress(rs.getLong("id"), rs.getString("title"),
                rs.getLong("total"), rs.getLong("correct"), rs.getLong("due")));
        long total = byTopic.stream().mapToLong(TopicProgress::total).sum();
        long correct = byTopic.stream().mapToLong(TopicProgress::correct).sum();
        long due = byTopic.stream().mapToLong(TopicProgress::due).sum();
        return new Progress(total, correct, due, byTopic);
    }

    private static Question question(long id, long topicId, String prompt,
                                     String a, String b, String c, String d) {
        return new Question(id, topicId, prompt, List.of(a, b, c, d));
    }

    public record Topic(long id, String title, String description) {}
    public record Question(long id, long topicId, String prompt, List<String> options) {}
    public record ReviewQuestion(Question question, String topicTitle, String nextReviewAt) {}
    public record AnswerRequest(@NotNull @Min(1) Long questionId,
                                @NotNull @Min(1) @Max(4) Integer choice,
                                @Size(max = 1500) String reason) {}
    public record AnswerResult(boolean correct, int correctChoice, String explanation,
                               long totalAttempts, long correctAttempts, int reviewIntervalDays,
                               String nextReviewAt, long attemptId) {}
    public record TopicProgress(long id, String title, long total, long correct, long due) {}
    public record Progress(long total, long correct, long due, List<TopicProgress> byTopic) {}
    private record AnswerKey(int correctChoice, String explanation) {}
}
