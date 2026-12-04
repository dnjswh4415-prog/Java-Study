package com.example.studycoach;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

/** Free recall with explicit SELF assessment. No keywords, AI, or objective correctness score. */
@Service
public class RecallService {
    private static final String LIMITATION = "선택지 없는 인출 연습·자기평가입니다. 참고 답안은 내부 작성 자료이며 자동 정오답 채점·AI 평가·숙련도 판정이 아닙니다. 객관식 기록·일일 목표와 별도 집계합니다.";
    private final JdbcTemplate jdbc;
    public RecallService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional(readOnly = true)
    public List<Question> questions() {
        return jdbc.query("""
                SELECT q.id, q.topic_id, t.title AS topic_title, q.title, q.prompt, q.version_label,
                       r.next_review_at,
                       CASE WHEN r.next_review_at <= CURRENT_TIMESTAMP THEN 'REVIEW'
                            WHEN r.question_id IS NULL THEN 'NEW' ELSE 'EARLY' END AS category
                  FROM recall_questions q JOIN topics t ON t.id=q.topic_id
                  LEFT JOIN recall_review_schedules r ON r.question_id=q.id
                 ORDER BY CASE WHEN r.next_review_at <= CURRENT_TIMESTAMP THEN 0
                               WHEN r.question_id IS NULL THEN 1 ELSE 2 END,
                          r.next_review_at, q.id
                """, (rs, row) -> new Question(rs.getLong("id"), rs.getLong("topic_id"),
                rs.getString("topic_title"), rs.getString("title"), rs.getString("prompt"),
                rs.getString("version_label"), rs.getString("category"),
                rs.getTimestamp("next_review_at") == null ? null : rs.getTimestamp("next_review_at").toLocalDateTime()));
    }

    @Transactional
    public Session start(long questionId) {
        // The question row is the single lock for start/submit/assess, including different tabs.
        lockQuestion(questionId);
        List<Long> pending = jdbc.query("SELECT id FROM recall_sessions WHERE question_id=? AND assessed_at IS NULL ORDER BY id LIMIT 1",
                (rs, row) -> rs.getLong(1), questionId);
        if (!pending.isEmpty()) return get(pending.getFirst());
        var key = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            var ps = connection.prepareStatement("""
                    INSERT INTO recall_sessions(question_id,title_snapshot,prompt_snapshot,reference_snapshot,
                                                rubric_snapshot,version_snapshot,practice_id_snapshot)
                    SELECT id,title,prompt,reference_answer,rubric,version_label,practice_question_id
                      FROM recall_questions WHERE id=?
                    """, new String[]{"ID"});
            ps.setLong(1, questionId);
            return ps;
        }, key);
        if (key.getKey() == null) throw new IllegalStateException("인출 기록 ID가 없습니다.");
        return get(key.getKey().longValue());
    }

    @Transactional(readOnly = true)
    public Session get(long id) {
        List<Session> rows = jdbc.query("""
                SELECT s.*, q.topic_id, t.title AS topic_title
                  FROM recall_sessions s JOIN recall_questions q ON q.id=s.question_id
                  JOIN topics t ON t.id=q.topic_id WHERE s.id=?
                """, (rs, row) -> {
            boolean answered = rs.getTimestamp("answered_at") != null;
            boolean assessed = rs.getTimestamp("assessed_at") != null;
            return new Session(rs.getLong("id"), rs.getLong("question_id"), rs.getLong("topic_id"),
                    rs.getString("topic_title"), rs.getString("title_snapshot"), rs.getString("prompt_snapshot"),
                    rs.getString("version_snapshot"), assessed ? "ASSESSED" : answered ? "ANSWERED" : "OPEN",
                    answered ? rs.getString("answer") : null,
                    answered ? new Feedback(rs.getString("reference_snapshot"), rs.getString("rubric_snapshot"),
                            rs.getLong("practice_id_snapshot"), "SELF") : null,
                    rs.getString("self_rating"),
                    rs.getTimestamp("next_review_snapshot") == null ? null : rs.getTimestamp("next_review_snapshot").toLocalDateTime(),
                    rs.getObject("schedule_changed", Boolean.class), LIMITATION);
        }, id);
        if (rows.isEmpty()) throw missing();
        return rows.getFirst();
    }

    @Transactional
    public Session submit(long id, String answer) {
        lockSessionQuestion(id);
        if (!get(id).status().equals("OPEN")) throw conflict("이미 제출한 답변은 변경할 수 없습니다.");
        // Controller validation is repeated here so non-HTTP callers cannot bypass it.
        if (answer == null || answer.isBlank() || answer.length() > 3000)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "답변은 1~3000자이며 공백만 제출할 수 없습니다.");
        jdbc.update("UPDATE recall_sessions SET answer=?, answered_at=CURRENT_TIMESTAMP WHERE id=?", answer.strip(), id);
        return get(id);
    }

    @Transactional
    public Session assess(long id, Rating rating) {
        long questionId = lockSessionQuestion(id);
        Session session = get(id);
        if (session.status().equals("OPEN")) throw conflict("먼저 답변을 제출해야 합니다.");
        if (session.status().equals("ASSESSED")) throw conflict("자기평가는 이미 저장되었습니다.");
        if (rating == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "자기평가가 필요합니다.");
        LocalDateTime now = LocalDateTime.now();
        List<Schedule> schedules = jdbc.query("SELECT streak,next_review_at FROM recall_review_schedules WHERE question_id=?",
                (rs, row) -> new Schedule(rs.getInt("streak"), rs.getTimestamp("next_review_at").toLocalDateTime()), questionId);
        Schedule previous = schedules.isEmpty() ? null : schedules.getFirst();
        boolean early = previous != null && previous.nextReviewAt().isAfter(now);
        int streak = 0;
        int days = rating == Rating.AGAIN ? 1 : 2;
        if (rating == Rating.GOOD) {
            var plan = ReviewPlanner.plan(true, previous == null ? 0 : previous.streak());
            streak = plan.streak();
            days = plan.intervalDays();
        }
        LocalDateTime next = now.plusDays(days);
        // Repeated early GOOD/HARD must not inflate streaks or push the due date further away.
        // Early AGAIN may only shorten, never postpone, the existing date.
        boolean changed = !early || rating == Rating.AGAIN;
        if (early) {
            if (rating != Rating.AGAIN) { next = previous.nextReviewAt(); streak = previous.streak(); }
            else if (previous.nextReviewAt().isBefore(next)) next = previous.nextReviewAt();
        }
        if (changed) jdbc.update("""
                MERGE INTO recall_review_schedules(question_id,streak,next_review_at,updated_at)
                KEY(question_id) VALUES (?,?,?,CURRENT_TIMESTAMP)
                """, questionId, streak, Timestamp.valueOf(next));
        jdbc.update("""
                UPDATE recall_sessions SET self_rating=?,assessed_at=CURRENT_TIMESTAMP,
                                           next_review_snapshot=?,schedule_changed=? WHERE id=?
                """, rating.name(), Timestamp.valueOf(next), changed, id);
        return get(id);
    }

    @Transactional(readOnly = true)
    public List<History> history(int limit) {
        return jdbc.query("""
                SELECT id,question_id,title_snapshot,created_at,answered_at,assessed_at,self_rating
                  FROM recall_sessions ORDER BY id DESC LIMIT ?
                """, (rs, row) -> new History(rs.getLong("id"), rs.getLong("question_id"),
                rs.getString("title_snapshot"), rs.getTimestamp("created_at").toLocalDateTime(),
                rs.getTimestamp("assessed_at") != null ? "ASSESSED" : rs.getTimestamp("answered_at") != null ? "ANSWERED" : "OPEN",
                rs.getString("self_rating")), limit);
    }

    private void lockQuestion(long questionId) {
        if (jdbc.query("SELECT id FROM recall_questions WHERE id=? FOR UPDATE", (rs, row) -> rs.getLong(1), questionId).isEmpty())
            throw missing();
    }
    private long lockSessionQuestion(long id) {
        List<Long> questions = jdbc.query("SELECT question_id FROM recall_sessions WHERE id=?", (rs, row) -> rs.getLong(1), id);
        if (questions.isEmpty()) throw missing();
        long questionId = questions.getFirst();
        lockQuestion(questionId);
        return questionId;
    }
    private static ResponseStatusException missing() { return new ResponseStatusException(HttpStatus.NOT_FOUND, "인출 문제·기록을 찾을 수 없습니다."); }
    private static ResponseStatusException conflict(String reason) { return new ResponseStatusException(HttpStatus.CONFLICT, reason); }

    public enum Rating { AGAIN, HARD, GOOD }
    public record Question(long id, long topicId, String topicTitle, String title, String prompt,
                           String version, String category, LocalDateTime nextReviewAt) {}
    public record Feedback(String referenceAnswer, String rubric, long practiceQuestionId, String assessmentType) {}
    public record Session(long id, long questionId, long topicId, String topicTitle, String title, String prompt,
                          String version, String status, String answer, Feedback feedback, String selfRating,
                          LocalDateTime nextReviewAt, Boolean scheduleChanged, String limitation) {}
    public record History(long id, long questionId, String title, LocalDateTime createdAt, String status, String selfRating) {}
    private record Schedule(int streak, LocalDateTime nextReviewAt) {}
}
