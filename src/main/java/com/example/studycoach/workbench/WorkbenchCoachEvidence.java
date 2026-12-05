package com.example.studycoach.workbench;

import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import static org.springframework.http.HttpStatus.CONFLICT;

/** Short-lived, bounded server observations. No source or private test input is retained here. */
@Component
public class WorkbenchCoachEvidence {
    private static final long TTL = Duration.ofMinutes(15).toNanos();
    private static final int LIMIT = 128;
    private final Map<String, Entry> entries = new LinkedHashMap<>();

    public synchronized String issue(long taskId, String code, boolean submitted, int passed, int total, String feedback) {
        long now = System.nanoTime();
        entries.values().removeIf(entry -> now - entry.issuedAt() >= TTL);
        while (entries.size() >= LIMIT) entries.remove(entries.keySet().iterator().next());
        String token = UUID.randomUUID().toString();
        String safe = submitted
                ? (passed == total ? "전체 제출 테스트 통과" : feedback.contains(" 실행 오류:")
                  ? "전체 제출 실행 오류. 상세 출력과 비공개 입력은 전달하지 않음."
                  : "전체 제출 출력 불일치. 비공개 입력과 출력은 전달하지 않음.")
                : feedback.substring(0, Math.min(1200, feedback.length()));
        entries.put(token, new Entry(taskId, digest(code), now,
                new Observation(submitted ? "submission" : "sample", passed, total, safe)));
        return token;
    }

    public synchronized Observation require(String token, long taskId, String code) {
        var entry = entries.get(token);
        if (entry == null || System.nanoTime() - entry.issuedAt() >= TTL ||
                entry.taskId() != taskId || !entry.digest().equals(digest(code))) {
            throw new ResponseStatusException(CONFLICT, "현재 코드의 채점 결과를 다시 실행해 주세요.");
        }
        return entry.observation();
    }

    private static String digest(String code) {
        try {
            return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(code.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private record Entry(long taskId, String digest, long issuedAt, Observation observation) {}
    public record Observation(String kind, int passedTests, int totalTests, String feedback) {}
}
