package com.example.studycoach;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** A small, deterministic starting-point check; grading never calls an AI provider or changes spaced repetition. */
@Service
public class DiagnosticService {
    private static final String LIMITATION =
            "Java·Spring·DB 각 4개 개념 중 1개씩, 총 3문제입니다. 현재 문항은행은 개념당 2문항이지만 표본이 작고 재노출되므로 실력·자격·향상을 판정할 수 없습니다.";
    private final JdbcTemplate jdbc;

    public DiagnosticService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional
    public Session start() {
        // Serialize starts for this local single-user DB; two requests must not pick the same least-seen item.
        List<Long> locked = jdbc.query("SELECT id FROM topics WHERE id IN (1, 2, 3) ORDER BY id FOR UPDATE",
                (rs, row) -> rs.getLong("id"));
        if (!locked.equals(List.of(1L, 2L, 3L)))
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "진단 주제가 준비되지 않았습니다.");
        List<Seed> seeds = jdbc.query("""
                SELECT q.id, q.topic_id, q.correct_choice, q.explanation,
                       tag.concept_key, tag.concept_title, link.practice_question_id,
                       (SELECT COUNT(*) FROM diagnostic_item_concepts ic
                         WHERE ic.concept_key = tag.concept_key) AS concept_uses,
                       (SELECT COALESCE(MAX(ic.session_id), 0) FROM diagnostic_item_concepts ic
                         WHERE ic.concept_key = tag.concept_key) AS concept_last,
                       (SELECT COUNT(*) FROM diagnostic_items d
                         WHERE d.question_id = q.id) AS question_uses,
                       (SELECT COALESCE(MAX(d.session_id), 0) FROM diagnostic_items d
                         WHERE d.question_id = q.id) AS question_last
                  FROM questions q JOIN question_meta m ON m.question_id = q.id
                  JOIN diagnostic_concept_tags tag ON tag.question_id = q.id
                  JOIN diagnostic_practice_links link ON link.diagnostic_question_id = q.id
                  JOIN questions practice ON practice.id = link.practice_question_id AND practice.topic_id = q.topic_id
                  JOIN question_meta pm ON pm.question_id = practice.id AND pm.track = 'PRACTICE'
                  JOIN practice_concept_tags pt ON pt.question_id = practice.id AND pt.concept_key = tag.concept_key
                 WHERE q.topic_id IN (1, 2, 3) AND m.track = 'DIAGNOSTIC'
                 ORDER BY q.topic_id, q.id
                """, (rs, row) -> new Seed(rs.getLong("topic_id"), rs.getLong("id"),
                rs.getInt("correct_choice"), rs.getString("explanation"),
                rs.getString("concept_key"), rs.getString("concept_title"),
                rs.getLong("concept_uses"), rs.getLong("concept_last"),
                rs.getLong("question_uses"), rs.getLong("question_last"), rs.getLong("practice_question_id")));
        int total = jdbc.queryForObject("""
                SELECT COUNT(*) FROM questions q JOIN question_meta m ON m.question_id = q.id
                 WHERE q.topic_id IN (1, 2, 3) AND m.track = 'DIAGNOSTIC'
                """, Integer.class);
        Map<Long, List<Seed>> pools = seeds.stream().collect(Collectors.groupingBy(Seed::topicId));
        if (seeds.size() != total || !pools.keySet().equals(Set.of(1L, 2L, 3L))
                || pools.values().stream().anyMatch(pool -> pool.stream()
                    .map(Seed::conceptKey).distinct().count() < 4)) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "진단 문항·개념 태그와 같은 개념의 연습 연결이 모두 준비되지 않았습니다.");
        }
        KeyHolder key = new GeneratedKeyHolder();
        jdbc.update(connection -> connection.prepareStatement(
                "INSERT INTO diagnostic_sessions DEFAULT VALUES", new String[]{"ID"}), key);
        if (key.getKey() == null) throw new IllegalStateException("진단 세션 ID가 생성되지 않았습니다.");
        long id = key.getKey().longValue();
        // Balance concepts first; within the chosen concept prefer unseen/less-seen questions.
        // All started sessions count as exposure, including abandoned sessions.
        Comparator<Seed> leastSeen = Comparator.comparingLong(Seed::conceptUses)
                .thenComparingLong(Seed::conceptLast)
                .thenComparingLong(Seed::questionUses)
                .thenComparingLong(Seed::questionLast)
                .thenComparingLong(Seed::questionId);
        for (int i = 0; i < 3; i++) {
            Seed seed = pools.get((long) i + 1).stream().min(leastSeen).orElseThrow();
            jdbc.update("""
                    INSERT INTO diagnostic_items(session_id, question_id, display_order,
                                                 correct_choice_snapshot, explanation_snapshot, prior_exposure_count)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """, id, seed.questionId(), i + 1, seed.correctChoice(), seed.explanation(), seed.questionUses());
            jdbc.update("""
                    INSERT INTO diagnostic_item_concepts(session_id, question_id, concept_key, concept_title)
                    VALUES (?, ?, ?, ?)
                    """, id, seed.questionId(), seed.conceptKey(), seed.conceptTitle());
            jdbc.update("""
                    INSERT INTO diagnostic_item_practice_links
                    (session_id, question_id, practice_question_id, snapshot_basis)
                    VALUES (?, ?, ?, 'SESSION_START')
                    """, id, seed.questionId(), seed.practiceQuestionId());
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
                       d.explanation_snapshot, d.prior_exposure_count,
                       COALESCE(ic.concept_key, 'LEGACY') AS concept_key,
                       COALESCE(ic.concept_title, '이전 기록(미분류)') AS concept_title,
                       COALESCE(saved_link.practice_question_id, link.practice_question_id,
                         (SELECT MIN(pq.id) FROM questions pq JOIN question_meta pm ON pm.question_id = pq.id
                           WHERE pq.topic_id = q.topic_id AND pm.track = 'PRACTICE')) AS linked_practice_id
                  FROM diagnostic_items d
                  JOIN questions q ON q.id = d.question_id
                  JOIN topics t ON t.id = q.topic_id
                  LEFT JOIN diagnostic_item_concepts ic
                    ON ic.session_id = d.session_id AND ic.question_id = d.question_id
                  LEFT JOIN diagnostic_practice_links link ON link.diagnostic_question_id = q.id
                  LEFT JOIN diagnostic_item_practice_links saved_link
                    ON saved_link.session_id = d.session_id AND saved_link.question_id = d.question_id
                 WHERE d.session_id = ? ORDER BY d.display_order
                """, (rs, row) -> new Item(rs.getLong("question_id"), rs.getLong("topic_id"),
                rs.getString("topic_title"), rs.getString("prompt"),
                List.of(rs.getString("option_a"), rs.getString("option_b"),
                        rs.getString("option_c"), rs.getString("option_d")),
                rs.getObject("selected_choice", Integer.class),
                rs.getObject("is_correct", Boolean.class),
                rs.getInt("correct_choice_snapshot"), rs.getString("explanation_snapshot"),
                rs.getString("concept_key"), rs.getString("concept_title"),
                rs.getLong("linked_practice_id"), rs.getObject("prior_exposure_count", Long.class)), id);
        boolean done = completed.getFirst();
        List<Question> questions = items.stream().map(item -> new Question(item.questionId(),
                item.topicId(), item.topicTitle(), item.prompt(), item.options())).toList();
        // No answer keys, concept cues or explanations are serialized before the entire exam is submitted.
        if (!done) return new Session(id, false, questions, List.of(), null, LIMITATION);
        List<Feedback> feedback = items.stream().map(item -> new Feedback(item.questionId(),
                item.topicTitle(), item.conceptKey(), item.conceptTitle(), item.selectedChoice(),
                item.correctChoice(), item.isCorrect(), item.explanation(), item.linkedPracticeId(),
                item.priorExposureCount())).toList();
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
        for (Key item : keys) {
            if (!submitted.containsKey(item.questionId())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "현재 진단에 속하지 않는 문제가 있습니다.");
        }
        for (Key item : keys) {
            int choice = submitted.get(item.questionId());
            jdbc.update("""
                    UPDATE diagnostic_items SET selected_choice = ?, is_correct = ?
                     WHERE session_id = ? AND question_id = ?
                    """, choice, choice == item.correctChoice(), id, item.questionId());
        }
        jdbc.update("UPDATE diagnostic_sessions SET completed_at = CURRENT_TIMESTAMP WHERE id = ?", id);
        return get(id);
    }

    public record Answer(Long questionId, Integer choice) {}
    public record Question(long questionId, long topicId, String topicTitle,
                           String prompt, List<String> options) {}
    public record Feedback(long questionId, String topicTitle, String conceptKey, String conceptTitle,
                           int selectedChoice, int correctChoice, boolean correct,
                           String explanation, long practiceQuestionId, Long priorExposureCount) {}
    public record Session(long id, boolean completed, List<Question> questions,
                          List<Feedback> feedback, Integer correctCount, String limitation) {}
    private record Seed(long topicId, long questionId, int correctChoice, String explanation,
                        String conceptKey, String conceptTitle, long conceptUses, long conceptLast,
                        long questionUses, long questionLast, long practiceQuestionId) {}
    private record Key(long questionId, int correctChoice) {}
    private record Item(long questionId, long topicId, String topicTitle, String prompt,
                        List<String> options, Integer selectedChoice, Boolean isCorrect,
                        int correctChoice, String explanation, String conceptKey,
                        String conceptTitle, long linkedPracticeId, Long priorExposureCount) {}
}
