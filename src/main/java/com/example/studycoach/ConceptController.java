package com.example.studycoach;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Curated local reference content. Keyword search is deliberately not presented as AI or RAG. */
@RestController
@RequestMapping("/api/concepts")
public class ConceptController {
    private final JdbcTemplate jdbc;

    public ConceptController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping
    public ConceptPage list(@RequestParam(defaultValue = "") String query,
                            @RequestParam(required = false) Long topicId,
                            @RequestParam(defaultValue = "20") int limit) {
        String term = query.strip().toLowerCase(Locale.ROOT);
        if (term.length() > 80 || (topicId != null && topicId < 1) || limit < 1 || limit > 30) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "검색어 또는 조회 범위를 확인해 주세요.");
        }
        List<ConceptCard> matches = cards().stream()
                .filter(card -> topicId == null || card.topicId() == topicId)
                .filter(card -> term.isEmpty() || relevance(card, term) < 10)
                .sorted(Comparator.comparingInt((ConceptCard card) -> relevance(card, term))
                        .thenComparingLong(ConceptCard::id))
                .toList();
        return new ConceptPage(matches.stream().limit(limit).toList(), matches.size());
    }

    @GetMapping("/{id}")
    public ConceptCard detail(@PathVariable long id) {
        return cards().stream().filter(card -> card.id() == id).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "개념 자료가 없습니다."));
    }

    private List<ConceptCard> cards() {
        return jdbc.query("""
                SELECT c.id, c.topic_id, t.title AS topic_title, c.practice_question_id,
                       c.title, c.why_it_matters, c.practical_example, c.misconception, c.example_code
                  FROM concept_cards c JOIN topics t ON t.id = c.topic_id
                 ORDER BY c.id
                """, (rs, row) -> new ConceptCard(rs.getLong("id"), rs.getLong("topic_id"),
                rs.getString("topic_title"), rs.getLong("practice_question_id"),
                rs.getString("title"), rs.getString("why_it_matters"),
                rs.getString("practical_example"), rs.getString("misconception"),
                rs.getString("example_code")));
    }

    private static int relevance(ConceptCard card, String term) {
        if (term.isEmpty()) return 0;
        if (contains(card.title(), term)) return 0;
        if (contains(card.topicTitle(), term)) return 1;
        if (contains(card.whyItMatters(), term)) return 2;
        if (contains(card.practicalExample(), term)) return 3;
        if (contains(card.misconception(), term)) return 4;
        if (contains(card.exampleCode(), term)) return 5;
        return 10;
    }

    private static boolean contains(String value, String term) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(term);
    }

    public record ConceptCard(long id, long topicId, String topicTitle, long practiceQuestionId,
                              String title, String whyItMatters, String practicalExample,
                              String misconception, String exampleCode) {}
    public record ConceptPage(List<ConceptCard> items, int totalMatches) {}
}
