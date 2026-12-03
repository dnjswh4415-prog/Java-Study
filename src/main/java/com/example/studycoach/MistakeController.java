package com.example.studycoach;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** An error notebook derived from actual attempts; notes never change the attempt history. */
@RestController
@RequestMapping("/api/mistakes")
public class MistakeController {
    private final JdbcTemplate jdbc;

    public MistakeController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping
    public MistakePage list(@RequestParam(required = false) Long topicId,
                            @RequestParam(defaultValue = "ALL") Status status,
                            @RequestParam(defaultValue = "10") int limit,
                            @RequestParam(defaultValue = "0") int offset) {
        if ((topicId != null && topicId < 1) || limit < 1 || limit > 50 || offset < 0 || offset > 10000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "조회 범위를 확인해 주세요.");
        }
        // The optional SQL fragment is a constant; only the topic ID is bound as a value.
        String topicFilter = topicId == null ? "" : " AND q.topic_id = ?";
        String summarySql = """
                SELECT COUNT(*) AS total,
                       COALESCE(SUM(CASE WHEN NOT latest.is_correct THEN 1 ELSE 0 END), 0) AS unresolved
                  FROM questions q
                  JOIN attempts latest ON latest.id = (SELECT MAX(a.id) FROM attempts a WHERE a.question_id = q.id)
                 WHERE EXISTS (SELECT 1 FROM attempts wrong WHERE wrong.question_id = q.id AND NOT wrong.is_correct)
                """ + topicFilter;
        Summary summary = jdbc.queryForObject(summarySql,
                (rs, row) -> new Summary(rs.getLong("total"), rs.getLong("unresolved")),
                topicId == null ? new Object[]{} : new Object[]{topicId});
        long filteredTotal = switch (status) {
            case ALL -> summary.total();
            case UNRESOLVED -> summary.unresolved();
            case RESOLVED -> summary.total() - summary.unresolved();
        };
        String listSql = """
                SELECT q.id, q.topic_id, t.title, q.prompt,
                       q.option_a, q.option_b, q.option_c, q.option_d,
                       q.correct_choice, q.explanation, wrong.selected_choice, wrong.learner_reason,
                       wrong.created_at AS wrong_at, latest.is_correct AS last_correct,
                       r.next_review_at, n.cause, n.note, n.updated_at AS note_updated_at
                  FROM questions q
                  JOIN topics t ON t.id = q.topic_id
                  JOIN attempts wrong ON wrong.id =
                       (SELECT MAX(a.id) FROM attempts a WHERE a.question_id = q.id AND NOT a.is_correct)
                  JOIN attempts latest ON latest.id =
                       (SELECT MAX(a.id) FROM attempts a WHERE a.question_id = q.id)
                  LEFT JOIN review_schedules r ON r.question_id = q.id
                  LEFT JOIN mistake_notes n ON n.question_id = q.id
                 WHERE 1 = 1
                """ + topicFilter + """
                   AND (? = 'ALL' OR (? = 'RESOLVED' AND latest.is_correct)
                                     OR (? = 'UNRESOLVED' AND NOT latest.is_correct))
                 ORDER BY wrong.created_at DESC, wrong.id DESC
                 LIMIT ? OFFSET ?
                """;
        List<Object> args = new ArrayList<>();
        if (topicId != null) args.add(topicId);
        args.add(status.name());
        args.add(status.name());
        args.add(status.name());
        args.add(limit);
        args.add(offset);
        List<MistakeItem> items = jdbc.query(listSql, (rs, row) -> {
            List<String> choices = List.of(rs.getString("option_a"), rs.getString("option_b"),
                    rs.getString("option_c"), rs.getString("option_d"));
            int chosen = rs.getInt("selected_choice");
            int answer = rs.getInt("correct_choice");
            return new MistakeItem(rs.getLong("id"), rs.getLong("topic_id"), rs.getString("title"),
                    rs.getString("prompt"), chosen, choices.get(chosen - 1), rs.getString("learner_reason"),
                    answer, choices.get(answer - 1), rs.getString("explanation"), rs.getBoolean("last_correct"),
                    text(rs.getTimestamp("wrong_at")), text(rs.getTimestamp("next_review_at")),
                    rs.getString("cause"), rs.getString("note"), text(rs.getTimestamp("note_updated_at")));
        }, args.toArray());
        return new MistakePage(items, summary.total(), summary.unresolved(),
                summary.total() - summary.unresolved(), filteredTotal,
                (long) offset + items.size() < filteredTotal);
    }

    @PutMapping("/{questionId}/note")
    @Transactional
    public NoteResult saveNote(@PathVariable long questionId, @Valid @RequestBody NoteRequest request) {
        Integer wrongs = jdbc.queryForObject("""
                SELECT COUNT(*) FROM attempts WHERE question_id = ? AND NOT is_correct
                """, Integer.class, questionId);
        if (wrongs == null || wrongs == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "오답 기록을 찾을 수 없습니다.");
        }
        String note = request.note().trim();
        LocalDateTime updatedAt = LocalDateTime.now();
        jdbc.update("""
                MERGE INTO mistake_notes (question_id, cause, note, updated_at)
                KEY (question_id) VALUES (?, ?, ?, ?)
                """, questionId, request.cause().name(), note, Timestamp.valueOf(updatedAt));
        return new NoteResult(request.cause().name(), note, updatedAt.toString());
    }

    private static String text(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime().toString();
    }

    public enum Status { ALL, UNRESOLVED, RESOLVED }
    public enum Cause { CONCEPT, CARELESS, MISREAD, OTHER }
    public record NoteRequest(@NotNull Cause cause, @NotBlank @Size(max = 1500) String note) {}
    public record NoteResult(String cause, String note, String updatedAt) {}
    public record MistakeItem(long questionId, long topicId, String topicTitle, String prompt,
                              int selectedChoice, String selectedOption, String learnerReason,
                              int correctChoice, String correctOption, String explanation,
                              boolean resolved, String wrongAt, String nextReviewAt,
                              String cause, String note, String noteUpdatedAt) {}
    public record MistakePage(List<MistakeItem> items, long totalMistakes, long unresolved,
                              long resolved, long filteredTotal, boolean hasMore) {}
    private record Summary(long total, long unresolved) {}
}
