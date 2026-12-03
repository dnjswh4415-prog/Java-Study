package com.example.studycoach;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/goals")
public class StudyGoalController {
    private final JdbcTemplate jdbc;

    public StudyGoalController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/daily")
    public DailyGoal daily() {
        List<Integer> configured = jdbc.query("SELECT target_count FROM daily_goals WHERE id=1",
                (rs, row) -> rs.getInt("target_count"));
        int target = configured.isEmpty() ? 3 : configured.getFirst();
        Integer done = jdbc.queryForObject("SELECT COUNT(*) FROM attempts WHERE CAST(created_at AS DATE) = CURRENT_DATE",
                Integer.class);
        int solved = done == null ? 0 : done;
        return new DailyGoal(target, solved, Math.max(0, target - solved), solved >= target);
    }

    @PutMapping("/daily")
    @Transactional
    public DailyGoal update(@Valid @RequestBody GoalRequest request) {
        jdbc.update("MERGE INTO daily_goals (id, target_count, updated_at) KEY (id) VALUES (1, ?, CURRENT_TIMESTAMP)",
                request.target());
        return daily();
    }

    public record GoalRequest(@NotNull @Min(1) @Max(20) Integer target) {}
    public record DailyGoal(int target, int done, int remaining, boolean achieved) {}
}
