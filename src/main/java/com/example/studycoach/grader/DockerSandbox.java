package com.example.studycoach.grader;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.FutureTask;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;

/** Submitted Java/SQL never executes in the Spring JVM. */
@Component
public class DockerSandbox {
    private static final int OUTPUT_LIMIT = 4096;
    private static final int JAVA_RUN_SECONDS = 12;
    private static final int JAVA_WALL_SECONDS = 35;
    private static final int SQL_WALL_SECONDS = 12;
    private static final String IMAGE = "java-study-judge:0.6.0";
    private static final String JAVA_SCRIPT = "cat > /tmp/Main.java && "
            + "timeout -k 1s 15s javac -J-Xmx160m -J-XX:ActiveProcessorCount=1 -proc:none -encoding UTF-8 -d /tmp /tmp/Main.java && "
            + "printf '%s' \"$TEST_INPUT\" | timeout -k 1s " + JAVA_RUN_SECONDS + "s java -Xmx160m -XX:ActiveProcessorCount=1 -cp /tmp Main";
    private static final String TRACE_SCRIPT = "cat > /tmp/Main.java && "
            + "timeout -k 1s 15s javac -J-Xmx128m -J-XX:ActiveProcessorCount=1 -proc:none -g -encoding UTF-8 -d /tmp /tmp/Main.java && "
            + "timeout -k 1s 12s java -Xmx48m -XX:ActiveProcessorCount=1 -XX:+UseSerialGC --add-modules jdk.jdi -cp /opt/judge TraceWorker";
    private final boolean enabled;
    private final java.util.concurrent.Semaphore execution = new java.util.concurrent.Semaphore(1);
    public DockerSandbox(@Value("${coach.grader.enabled:false}") boolean enabled) { this.enabled = enabled; }
    public boolean enabled() { return enabled; }
    public RunResult run(Kind kind, String code, String fixture, String input) {
        if (!execution.tryAcquire()) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"다른 격리 실행이 진행 중입니다.");
        try { return runIsolated(kind, code, fixture, input, false); }
        finally { execution.release(); }
    }
    public RunResult trace(String code, String input) {
        if (!execution.tryAcquire()) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"다른 격리 실행이 진행 중입니다.");
        try { return runIsolated(Kind.JAVA, code, "", input, true); }
        finally { execution.release(); }
    }
    private RunResult runIsolated(Kind kind, String code, String fixture, String input, boolean trace) {
        if (!enabled) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"격리 실행이 꺼져 있습니다. Docker 이미지 준비 후 명시적으로 활성화하세요.");
        String containerName = "java-study-judge-" + UUID.randomUUID();
        List<String> command = new ArrayList<>(List.of(
                "docker", "run", "-i", "--rm", "--pull=never", "--name=" + containerName,
                "--network=none", "--read-only", "--cap-drop=ALL",
                "--security-opt=no-new-privileges", "--pids-limit=64",
                "--memory=256m", "--memory-swap=256m", "--cpus=0.5",
                "--user=65534:65534", "--tmpfs=/tmp:rw,nosuid,nodev,size=32m",
                "--workdir=/tmp"));
        if (kind == Kind.JAVA) {
            command.add("--env=TEST_INPUT=" + input);
            command.addAll(List.of(trace ? "java-study-judge:trace-1" : IMAGE, "/bin/sh", "-c", trace ? TRACE_SCRIPT : JAVA_SCRIPT));
        } else {
            command.addAll(List.of(IMAGE, "java", "-Xmx160m", "-cp", "/opt/judge:/opt/judge/lib/*", "SqlWorker", fixture));
        }
        Process process = null;
        try {
            process = new ProcessBuilder(command).redirectErrorStream(true).start();
            final Process child = process;
            final long deadline = System.nanoTime() + Duration.ofSeconds(kind == Kind.JAVA ? JAVA_WALL_SECONDS : SQL_WALL_SECONDS).toNanos();
            // Drain stdout while the program is running. Waiting before draining can deadlock a full pipe.
            var outputTask = new FutureTask<byte[]>(() -> child.getInputStream().readNBytes(OUTPUT_LIMIT + 1));
            var inputTask = new FutureTask<Void>(() -> {
                try (var writer = child.getOutputStream()) { writer.write(code.getBytes(StandardCharsets.UTF_8)); }
                return null;
            });
            Thread.ofVirtual().start(outputTask);
            Thread.ofVirtual().start(inputTask);
            byte[] output;
            try {
                output = outputTask.get(Math.max(1, deadline-System.nanoTime()),TimeUnit.NANOSECONDS);
                if (output.length > OUTPUT_LIMIT) {
                    child.destroyForcibly();
                    return new RunResult(-1, "출력이 너무 깁니다(4KB 초과).");
                }
                if (!child.waitFor(Math.max(1, deadline-System.nanoTime()),TimeUnit.NANOSECONDS))
                    throw new TimeoutException();
                if (kind == Kind.JAVA && (child.exitValue() == 124 || child.exitValue() == 137))
                    return new RunResult(-1, "Java 컴파일/실행 시간 또는 자원 제한을 초과했습니다.");
                if (child.exitValue() >= 125 && child.exitValue() <= 127)
                    throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Docker 실행 실패: 로컬 이미지와 데몬 상태를 확인해 주세요.");
                // A terminated program can close stdin before the writer finishes. Nonzero is still a failed run.
                if (child.exitValue()==0) inputTask.get(Math.max(1,deadline-System.nanoTime()),TimeUnit.NANOSECONDS);
            } catch (TimeoutException e) {
                child.destroyForcibly();
                return new RunResult(-1, kind == Kind.JAVA
                        ? "Java 컨테이너 전체 시간 제한(" + JAVA_WALL_SECONDS + "초)을 초과했습니다."
                        : "실행 시간 제한(12초)을 초과했습니다.");
            } catch (ExecutionException e) {
                throw new IOException("격리 프로세스 입출력 실패",e);
            } finally {
                outputTask.cancel(true);
                inputTask.cancel(true);
            }
            return new RunResult(process.exitValue(), new String(output, StandardCharsets.UTF_8).strip());
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"격리 컨테이너를 시작할 수 없습니다. 로컬 이미지와 Docker를 확인해 주세요.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "채점이 중단되었습니다.");
        } finally {
            if (process != null && process.isAlive()) process.destroyForcibly();
            try {
                Process cleanup = new ProcessBuilder("docker", "rm", "-f", containerName).redirectErrorStream(true).start();
                if (!cleanup.waitFor(2, TimeUnit.SECONDS)) cleanup.destroyForcibly();
            } catch (IOException ignored) {
            } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
    }
    public enum Kind { JAVA, SQL }
    public record RunResult(int exitCode, String output) {}
}
