package com.example.studycoach.workbench;

import com.example.studycoach.grader.DockerSandbox;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="GRADER_SMOKE",matches="true")
class WorkbenchDockerSmokeTest {
    @Test
    void fixedDiagnosticExamplesReportCompilerAndRuntimeLocations() throws Exception {
        var mapper = new ObjectMapper();
        var controller = new WorkbenchController(new WorkbenchCatalog(mapper), new DockerSandbox(true),
                null, mapper, null, new WorkbenchCoachEvidence());
        String source = """
                public class Main {
                    public static void main(String[] args) {
                        int[] values = {};
                        System.out.println(values[0]);
                    }
                }
                """;
        var compilation = controller.run(1101, new WorkbenchController.Source(source.replace("values[0]", "missing")));
        assertFalse(compilation.correct());
        assertTrue(compilation.sampleDiagnostic().contains("Main.java:4: error: cannot find symbol"));
        var runtime = controller.run(1101, new WorkbenchController.Source(source));
        assertFalse(runtime.correct());
        assertTrue(runtime.sampleDiagnostic().contains("ArrayIndexOutOfBoundsException"));
        assertTrue(runtime.sampleDiagnostic().contains("at Main.main(Main.java:4)"));
        assertEquals(JavaErrorReview.Signal.SYMBOL,JavaErrorReview.classify(0,compilation.feedback()));
        assertEquals(JavaErrorReview.Signal.INDEX,JavaErrorReview.classify(0,runtime.feedback()));
    }

    @Test
    void preservesSampleMarkersWithoutGrantingCredit() throws Exception {
        var mapper = new ObjectMapper();
        var controller = new WorkbenchController(new WorkbenchCatalog(mapper), new DockerSandbox(true),
                null, mapper, null, new WorkbenchCoachEvidence());
        String source = """
                public class Main {
                    public static void main(String[] args) {
                        for (int n=1; n<=2; n++) {
                            System.out.println("@step 4 n=" + n);
                        }
                    }
                }
                """;
        var result = controller.run(1101, new WorkbenchController.Source(source));
        assertFalse(result.saved());
        assertFalse(result.correct());
        assertEquals(new WorkbenchController.OutputDifference(1, 1, 1, (int)'S', (int)'@'), result.sampleDifference());
        assertEquals(java.util.List.of("@step 4 n=1\n@step 4 n=2"), result.sampleOutputs());
    }

    @Test
    void referenceProgramsPassAll100RealContainerCases() throws Exception {
        var mapper = new ObjectMapper();
        var catalog = new WorkbenchCatalog(mapper);
        Map<String,String> solutions;
        try (var in = getClass().getResourceAsStream("/workbench-solutions.json")) {
            solutions = mapper.readValue(in, new TypeReference<>(){});
        }
        var sandbox = new DockerSandbox(true);
        for (var task : catalog.publicCatalog().tasks()) {
            for (var test : catalog.suite(task.id())) {
                var result = sandbox.run(DockerSandbox.Kind.valueOf(task.language()),
                        solutions.get(Long.toString(task.id())), test.fixture(), test.input());
                assertEquals(0, result.exitCode(), task.title()+": "+result.output());
                assertEquals(test.expected().strip(), result.output().replace("\r\n","\n").strip(),
                        task.title()+": "+test.input());
            }
        }
    }

    @Test
    void overfittedJavaAndSqlDoNotPassWholeSuite() throws Exception {
        var catalog = new WorkbenchCatalog(new ObjectMapper());
        var sandbox = new DockerSandbox(true);
        String constantJava = "public class Main { public static void main(String[] args) { System.out.println(\"SAME\"); } }";
        String hardcodedSql = "SELECT 'Backend', 2 UNION ALL SELECT 'Data', 1 UNION ALL SELECT 'Frontend', 1";
        for (long id : new long[]{1101,2101}) {
            var task = catalog.task(id);
            boolean allPassed = true;
            for (var test : catalog.suite(id)) {
                var result = sandbox.run(DockerSandbox.Kind.valueOf(task.language()),
                        id==1101?constantJava:hardcodedSql, test.fixture(), test.input());
                if (result.exitCode()!=0 || !test.expected().strip().equals(result.output().strip())) {
                    allPassed = false;
                    break;
                }
            }
            assertFalse(allPassed, "Overfitted example answer must fail: "+id);
        }
    }

    @Test
    void nonTerminatingAndOversizedOutputAreNotAccepted() {
        var sandbox = new DockerSandbox(true);
        assertNotEquals(0, sandbox.run(DockerSandbox.Kind.JAVA,
                "public class Main { public static void main(String[] x) { while(true) {} } }", "", "").exitCode());
        assertNotEquals(0, sandbox.run(DockerSandbox.Kind.JAVA,
                "public class Main { public static void main(String[] x) { System.out.print(\"x\".repeat(5000)); } }", "", "").exitCode());
    }
}
