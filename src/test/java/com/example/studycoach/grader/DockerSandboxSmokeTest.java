package com.example.studycoach.grader;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/** Opt-in real-container smoke test, run after building the judge image. */
@EnabledIfEnvironmentVariable(named = "GRADER_SMOKE", matches = "true")
class DockerSandboxSmokeTest {
    private final DockerSandbox sandbox = new DockerSandbox(true);

    @Test
    void javaRunsInsideAnIsolatedContainer() {
        var result = sandbox.run(DockerSandbox.Kind.JAVA,
                "import java.util.Scanner; public class Main { public static void main(String[] args) { "
                        + "Scanner s = new Scanner(System.in); System.out.println(s.nextLong()+s.nextLong()); } }",
                "", "1 2");
        assertEquals(0, result.exitCode(), result.output());
        assertEquals("3", result.output());
    }

    @Test
    void outputFloodStopsAtOutputLimitAndNextRunStillWorks() {
        var flood=sandbox.run(DockerSandbox.Kind.JAVA,
                "public class Main {public static void main(String[] a){while(true)System.out.println(\"0123456789\");}}","","");
        assertEquals(-1,flood.exitCode());
        assertEquals("출력이 너무 깁니다(4KB 초과).",flood.output());
        var next=sandbox.run(DockerSandbox.Kind.JAVA,"public class Main {public static void main(String[] a){System.out.println(42);}}","","");
        assertEquals(0,next.exitCode(),next.output());assertEquals("42",next.output());
    }
    @Test
    void runawayJavaStopsAndNextRunStillWorks() {
        var runaway = sandbox.run(DockerSandbox.Kind.JAVA,
                "public class Main {public static void main(String[] a){while(true){} }}", "", "");
        assertEquals(-1, runaway.exitCode(), runaway.output());
        org.junit.jupiter.api.Assertions.assertTrue(runaway.output().contains("시간"), runaway.output());
        var next = sandbox.run(DockerSandbox.Kind.JAVA,
                "public class Main {public static void main(String[] a){System.out.println(42);}}", "", "");
        assertEquals(0, next.exitCode(), next.output());
        assertEquals("42", next.output());
    }
    @Test
    void sqlReadOnlyUserProducesFixtureRowsAndRejectsWrites() {
        var correct = sandbox.run(DockerSandbox.Kind.SQL,
                "SELECT department, COUNT(*) FROM employees GROUP BY department", "A", "");
        assertEquals(0, correct.exitCode(), correct.output());
        assertEquals("Backend\t2\nData\t1\nFrontend\t1", correct.output());
        var forbidden = sandbox.run(DockerSandbox.Kind.SQL, "DROP TABLE employees", "A", "");
        assertNotEquals(0, forbidden.exitCode(), "SQL should be read-only");
    }
}
