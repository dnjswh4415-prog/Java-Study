package com.example.studycoach;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/concept-paths")
public class ConceptGraphController {
    private final JdbcTemplate jdbc;
    public ConceptGraphController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** BFS finds shortest manually-curated NEXT_STEP links, not statistically inferred mastery. */
    @GetMapping("/{id}")
    public PathResult path(@PathVariable long id,
                           @RequestParam(defaultValue = "3") int maxDepth,
                           @RequestParam(defaultValue = "10") int limit) {
        if (maxDepth < 1 || maxDepth > 4 || limit < 1 || limit > 20)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "depth 1~4, limit 1~20만 허용합니다.");
        Map<Long, String> titles = new HashMap<>();
        jdbc.query("SELECT id, title FROM concept_cards", (RowCallbackHandler) rs -> {
            titles.put(rs.getLong("id"), rs.getString("title"));
        });
        if (!titles.containsKey(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "개념을 찾을 수 없습니다.");
        Map<Long, List<Long>> edges = new HashMap<>();
        jdbc.query("SELECT from_concept_id, to_concept_id FROM concept_links ORDER BY from_concept_id, to_concept_id",
                (RowCallbackHandler) rs -> {
                    edges.computeIfAbsent(rs.getLong(1), ignored -> new ArrayList<>()).add(rs.getLong(2));
                });
        ArrayDeque<List<Long>> queue = new ArrayDeque<>();
        queue.add(List.of(id));
        Set<Long> seen = new HashSet<>();
        seen.add(id);
        List<NextStep> steps = new ArrayList<>();
        while (!queue.isEmpty() && steps.size() < limit) {
            List<Long> path = queue.removeFirst();
            if (path.size() - 1 >= maxDepth) continue;
            for (long to : edges.getOrDefault(path.getLast(), List.of())) {
                if (!seen.add(to) || !titles.containsKey(to)) continue;
                List<Long> next = new ArrayList<>(path);
                next.add(to);
                steps.add(new NextStep(to, titles.get(to), next.size() - 1, List.copyOf(next)));
                if (steps.size() >= limit) break;
                queue.add(List.copyOf(next));
            }
        }
        return new PathResult(id, titles.get(id), List.copyOf(steps),
                "수동 작성한 학습 순서의 최단 경로이며 실력 평가 또는 AI 추천이 아닙니다.");
    }
    public record NextStep(long conceptId, String title, int distance, List<Long> path) {}
    public record PathResult(long originId, String originTitle, List<NextStep> recommendations,
                             String limitation) {}
}
