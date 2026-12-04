package com.example.studycoach.grader;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.sql.PreparedStatement;
import java.util.concurrent.Semaphore;

@RestController
@RequestMapping("/api/grade")
public class GradeController {
    private static final Challenge JAVA = new Challenge(601, "JAVA", "정수 두 개의 합",
            "표준 입력에서 두 정수(long)를 읽고 합을 출력하세요. public class Main에 main 메서드를 작성합니다.",
            "1 2 → 3", 3);
    private static final Challenge SQL = new Challenge(602, "SQL", "부서별 인원 집계",
            "H2 SQL: employees(id INT, name VARCHAR, department VARCHAR, salary INT)에서 부서별 인원 수를 구하세요. 첫 번째 열은 department, 두 번째 열은 인원 수여야 합니다. 정렬은 자유입니다.",
            "Backend 2, Data 1, Frontend 1", 2);
    private static final List<Challenge> CHALLENGES = List.of(JAVA, SQL);
    private final JdbcTemplate jdbc;
    private final DockerSandbox sandbox;
    private final Semaphore singleSubmission = new Semaphore(1);

    public GradeController(JdbcTemplate jdbc, DockerSandbox sandbox) {
        this.jdbc = jdbc;
        this.sandbox = sandbox;
    }

    @GetMapping("/status")
    public GraderStatus status() { return new GraderStatus(sandbox.enabled(), "Docker 이미지 java-study-judge:0.6.0이 사전 준비되어야 합니다."); }

    @GetMapping("/challenges")
    public List<Challenge> challenges() { return CHALLENGES; }

    @PostMapping("/submissions")
    @ResponseStatus(HttpStatus.CREATED)
    public GradeResult submit(@Valid @RequestBody Submission submission) {
        Challenge challenge = CHALLENGES.stream().filter(c -> c.id() == submission.challengeId())
                .findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "문제를 찾을 수 없습니다."));
        if (!sandbox.enabled()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "격리 채점이 비활성화되어 있습니다.");
        if (!singleSubmission.tryAcquire()) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                "다른 채점이 진행 중입니다. 잠시 후 다시 시도하세요.");
        try {
            int passed = 0;
            String feedback = "모든 테스트를 통과했습니다.";
            String[][] tests = challenge.id() == JAVA.id() ? new String[][] {
                    {"", "1 2", "3"}, {"", "-7 3", "-4"}, {"", "1000000000 1000000000", "2000000000"}
            } : new String[][] {
                    {"A", "", "Backend\t2\nData\t1\nFrontend\t1"},
                    {"B", "", "Backend\t1\nData\t2\nFrontend\t2"}
            };
            for (int i = 0; i < tests.length; i++) {
                DockerSandbox.RunResult output = sandbox.run(challenge.id() == JAVA.id()
                        ? DockerSandbox.Kind.JAVA : DockerSandbox.Kind.SQL,
                        submission.code(), tests[i][0], tests[i][1]);
                if (output.exitCode() != 0) {
                    feedback = "테스트 " + (i + 1) + "에서 실행 오류: " + concise(output.output());
                    break;
                }
                if (!output.output().replace("\r\n", "\n").strip().equals(tests[i][2])) {
                    feedback = "테스트 " + (i + 1) + "의 결과가 예상과 다릅니다. 출력을 확인하세요.";
                    break;
                }
                passed++;
            }
            boolean correct = passed == tests.length;
            GeneratedKeyHolder keys = new GeneratedKeyHolder();
            int passedCount = passed;
            String finalFeedback = feedback;
            jdbc.update(connection -> {
                PreparedStatement statement = connection.prepareStatement("""
                        INSERT INTO code_submissions
                          (challenge_id, language, source_code, passed_tests, total_tests, is_correct, feedback)
                        VALUES (?, ?, ?, ?, ?, ?, ?)
                        """, new String[]{"ID"});
                statement.setLong(1, challenge.id());
                statement.setString(2, challenge.language());
                statement.setString(3, submission.code());
                statement.setInt(4, passedCount);
                statement.setInt(5, tests.length);
                statement.setBoolean(6, correct);
                statement.setString(7, finalFeedback);
                return statement;
            }, keys);
            if (keys.getKey() == null) throw new IllegalStateException("제출 기록이 생성되지 않았습니다.");
            return new GradeResult(keys.getKey().longValue(), challenge.id(), challenge.language(),
                    passed, tests.length, correct, feedback);
        } finally {
            singleSubmission.release();
        }
    }

    @GetMapping("/submissions")
    public List<GradeResult> history(@RequestParam(defaultValue = "10") int limit) {
        if (limit < 1 || limit > 20) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "조회 수는 1~20이어야 합니다.");
        return jdbc.query("""
                SELECT id, challenge_id, language, passed_tests, total_tests, is_correct, feedback
                  FROM code_submissions ORDER BY id DESC LIMIT ?
                """, (rs, n) -> new GradeResult(rs.getLong("id"), rs.getLong("challenge_id"),
                rs.getString("language"), rs.getInt("passed_tests"), rs.getInt("total_tests"),
                rs.getBoolean("is_correct"), rs.getString("feedback")), limit);
    }

    @GetMapping("/submissions/{id}")
    public GradeResult detail(@PathVariable long id) {
        List<GradeResult> rows = jdbc.query("""
                SELECT id, challenge_id, language, passed_tests, total_tests, is_correct, feedback
                  FROM code_submissions WHERE id = ?
                """, (rs, n) -> new GradeResult(rs.getLong("id"), rs.getLong("challenge_id"),
                rs.getString("language"), rs.getInt("passed_tests"), rs.getInt("total_tests"),
                rs.getBoolean("is_correct"), rs.getString("feedback")), id);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "제출 기록이 없습니다.");
        return rows.getFirst();
    }

    private static String concise(String text) {
        if (text == null || text.isBlank()) return "컴파일 또는 실행을 완료하지 못했습니다.";
        return text.substring(0, Math.min(text.length(), 1000));
    }

    public record Submission(@NotNull @Min(1) Long challengeId,
                             @NotBlank @Size(max = 5000) String code) {}
    public record Challenge(long id, String language, String title, String description, String example, int testCount) {}
    public record GraderStatus(boolean enabled, String requirement) {}
    public record GradeResult(long id, long challengeId, String language, int passedTests,
                              int totalTests, boolean correct, String feedback) {}
}
