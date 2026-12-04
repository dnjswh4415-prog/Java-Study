package com.example.studycoach;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A small, deterministic starting-point check; grading never calls an AI provider or changes spaced repetition. */
@Service
public class DiagnosticService {
    private static final String LIMITATION =
            "주제별 전용 문항 4개 중 1개씩, 총 3문제입니다. 실력·자격을 확정하거나 재응시 점수로 향상을 판정할 수 없습니다.";
    private final JdbcTemplate jdbc;

    public DiagnosticService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional
    public Session start() {
        List<Seed> seeds = jdbc.query("""
                SELECT q.id, q.topic_id, q.correct_choice, q.explanation
                  FROM questions q JOIN question_meta m ON m.question_id = q.id
                 WHERE q.topic_id IN (1, 2, 3) AND m.track = 'DIAGNOSTIC'
                 ORDER BY q.topic_id, q.id
                """, (rs, n) -> new Seed(rs.getLong("topic_id"), rs.getLong("id"),
                rs.getInt("correct_choice"), rs.getString("explanation")));
        Map<Long, List<Seed>> pools = new HashMap<>();
        for (Seed seed : seeds) pools.computeIfAbsent(seed.topicId(), ignored -> new java.util.ArrayList<>()).add(seed);
        if (pools.size() != 3 || !pools.keySet().containsAll(List.of(1L, 2L, 3L))
                || pools.values().stream().anyMatch(pool -> pool.size() < 2)) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "진단 전용 Java·Spring·DB 문제가 모두 준비되지 않았습니다.");
        }
        KeyHolder key = new GeneratedKeyHolder();
        jdbc.update(connection -> connection.prepareStatement(
                "INSERT INTO diagnostic_sessions DEFAULT VALUES", new String[]{"ID"}), key);
        if (key.getKey() == null) throw new IllegalStateException("진단 세션 ID가 생성되지 않았습니다.");
        long id = key.getKey().longValue();
        for (int i = 0; i < 3; i++) {
            List<Seed> topicPool = pools.get((long) i + 1);
            Seed seed = topicPool.get(Math.floorMod(id, topicPool.size()));
            jdbc.update("""
                    INSERT INTO diagnostic_items(session_id, question_id, display_order,
                                                 correct_choice_snapshot, explanation_snapshot)
                    VALUES (?, ?, ?, ?, ?)
                    """, id, seed.questionId(), i + 1, seed.correctChoice(), seed.explanation());
        }
        return get(id);
    }

    @Transactional(readOnly = true)
    public Session get(long id) {
        if (id < 1) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "진단 기록이 없습니다.");
        List<Boolean> completed = jdbc.query("""
                SELECT completed_at FROM diagnostic_sessions WHERE id = ?
                """, (rs, row) -> rs.getTimestamp("completed_at") != null, id);
        if (completed.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "진단 기록이 없습니다.");
        List<Item> items = jdbc.query("""
                SELECT d.question_id, q.topic_id, t.title AS topic_title, q.prompt,
                       q.option_a, q.option_b, q.option_c, q.option_d,
                       d.selected_choice, d.is_correct, d.correct_choice_snapshot,
                       d.explanation_snapshot,
                       COALESCE(link.practice_question_id,
                         (SELECT MIN(pq.id) FROM questions pq JOIN question_meta pm ON pm.question_id = pq.id
                           WHERE pq.topic_id = q.topic_id AND pm.track = 'PRACTICE')) AS linked_practice_id
                  FROM diagnostic_items d
                  JOIN questions q ON q.id = d.question_id
                  JOIN topics t ON t.id = q.topic_id
                  LEFT JOIN diagnostic_practice_links link ON link.diagnostic_question_id = q.id
                 WHERE d.session_id = ? ORDER BY d.display_order
                """, (rs, row) -> new Item(rs.getLong("question_id"), rs.getLong("topic_id"),
                rs.getString("topic_title"), rs.getString("prompt"),
                List.of(rs.getString("option_a"), rs.getString("option_b"),
                        rs.getString("option_c"), rs.getString("option_d")),
                rs.getObject("selected_choice", Integer.class),
                rs.getObject("is_correct", Boolean.class),
                rs.getInt("correct_choice_snapshot"), rs.getString("explanation_snapshot"),
                rs.getLong("linked_practice_id")), id);
        boolean done = completed.getFirst();
        List<Question> questions = items.stream().map(item -> new Question(item.questionId(),
                item.topicId(), item.topicTitle(), item.prompt(), item.options())).toList();
        // No answer keys or explanations are serialized before the entire exam is submitted.
        if (!done) return new Session(id, false, questions, List.of(), null, LIMITATION);
        List<Feedback> feedback = items.stream().map(item -> new Feedback(item.questionId(),
                item.topicTitle(), item.selectedChoice(), item.correctChoice(),
                item.isCorrect(), item.explanation(), item.linkedPracticeId())).toList();
        int correct = (int) feedback.stream().filter(Feedback::correct).count();
        return new Session(id, true, questions, feedback, correct, LIMITATION);
    }

    @Transactional
    public Session submit(long id, List<Answer> answers) {
        if (id < 1) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "진단 기록이 없습니다.");
        // Lock the session before validating and grading: two simultaneous submissions cannot both win.
        List<Boolean> completed = jdbc.query("""
                SELECT id, completed_at FROM diagnostic_sessions WHERE id = ? FOR UPDATE
                """, (rs, row) -> rs.getTimestamp("completed_at") != null, id);
        if (completed.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "진단 기록이 없습니다.");
        if (completed.getFirst()) throw new ResponseStatusException(HttpStatus.CONFLICT,
                "이미 제출한 진단은 다시 채점할 수 없습니다.");
        List<Key> keys = jdbc.query("""
                SELECT question_id, correct_choice_snapshot
                  FROM diagnostic_items WHERE session_id = ? ORDER BY display_order
                """, (rs, row) -> new Key(rs.getLong("question_id"),
                rs.getInt("correct_choice_snapshot")), id);
        if (keys.size() != 3 || answers == null || answers.size() != keys.size())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "세 문제 모두 한 번씩 답해야 합니다.");
        Map<Long, Integer> submitted = new HashMap<>();
        for (Answer answer : answers) {
            if (answer == null || answer.questionId() == null || answer.choice() == null
                    || answer.choice() < 1 || answer.choice() > 4
                    || submitted.putIfAbsent(answer.questionId(), answer.choice()) != null)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "중복되거나 잘못된 답입니다.");
        }
        for (Key key : keys) {
            Integer choice = submitted.get(key.questionId());
            if (choice == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "현재 진단에 속하지 않는 문제가 있습니다.");
        }
        for (Key key : keys) {
            int choice = submitted.get(key.questionId());
            jdbc.update("""
                    UPDATE diagnostic_items SET selected_choice = ?, is_correct = ?
                     WHERE session_id = ? AND question_id = ?
                    """, choice, choice == key.correctChoice(), id, key.questionId());
        }
        jdbc.update("UPDATE diagnostic_sessions SET completed_at = CURRENT_TIMESTAMP WHERE id = ?", id);
        return get(id);
    }

    public record Answer(Long questionId, Integer choice) {}
    public record Question(long questionId, long topicId, String topicTitle,
                           String prompt, List<String> options) {}
    public record Feedback(long questionId, String topicTitle, int selectedChoice,
                           int correctChoice, boolean correct, String explanation, long practiceQuestionId) {}
    public record Session(long id, boolean completed, List<Question> questions,
                          List<Feedback> feedback, Integer correctCount, String limitation) {}
    private record Seed(long topicId, long questionId, int correctChoice, String explanation) {}
    private record Key(long questionId, int correctChoice) {}
    private record Item(long questionId, long topicId, String topicTitle, String prompt,
                        List<String> options, Integer selectedChoice, Boolean isCorrect,
                        int correctChoice, String explanation, long linkedPracticeId) {}
}
