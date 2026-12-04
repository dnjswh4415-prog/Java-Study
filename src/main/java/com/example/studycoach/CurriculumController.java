package com.example.studycoach;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/curriculum")
public class CurriculumController {
    private final JdbcTemplate jdbc;
    public CurriculumController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    // Holdout diagnostic questions and keys are deliberately excluded.
    @GetMapping
    public List<PracticeEntry> list() {
        return jdbc.query("""
                SELECT q.id, q.topic_id, t.title AS topic_title, q.prompt,
                       m.difficulty, m.prerequisite_concept_id, m.source_url, m.version_label
                  FROM questions q JOIN question_meta m ON m.question_id = q.id
                  JOIN topics t ON t.id = q.topic_id
                 WHERE m.track = 'PRACTICE' ORDER BY q.topic_id, q.id
                """, (rs, row) -> new PracticeEntry(rs.getLong("id"), rs.getLong("topic_id"),
                rs.getString("topic_title"), rs.getString("prompt"), rs.getString("difficulty"),
                rs.getObject("prerequisite_concept_id", Long.class),
                rs.getString("source_url"), rs.getString("version_label")));
    }

    public record PracticeEntry(long questionId, long topicId, String topicTitle, String prompt,
                                String difficulty, Long prerequisiteConceptId,
                                String sourceUrl, String versionLabel) {}
}
