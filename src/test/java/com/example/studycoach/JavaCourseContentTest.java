package com.example.studycoach;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.ToolProvider;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class JavaCourseContentTest {
    @TempDir Path output;
    private final ObjectMapper mapper = new ObjectMapper();

    @Test void wholeCatalogHasRunnableExamplesThreeExercisesAndCrossLinks() throws Exception {
        JsonNode catalog = data("java-course.json");
        JsonNode lessons = catalog.required("lessons");
        JsonNode bank = data("java-exercises.json");
        assertEquals(4, catalog.required("chapters").size());
        assertEquals(12, lessons.size());
        assertEquals(13, bank.size()); // 12 lessons plus the integrated project
        var ids = new HashSet<String>();
        var files = new ArrayList<Path>();
        int number = 0;
        for (JsonNode lesson : lessons) {
            String id = lesson.required("id").asText();
            assertTrue(ids.add(id));
            assertEquals(number / 3, lesson.required("part").asInt());
            assertTrue(lesson.required("principle").size() >= 3);
            assertTrue(lesson.required("uses").size() >= 2);
            assertTrue(lesson.required("faq").size() >= 2);
            lesson.required("faq").forEach(faq -> assertTrue(faq.required("aliases").size() >= 3));
            lesson.required("sources").forEach(source -> assertTrue(source.get(1).asText().startsWith("https://docs.oracle.com/")));
            var group = bank.required(id);
            assertEquals(3, group.size(), id);
            assertTrue(group.get(1).hasNonNull("starter"), id);
            for (JsonNode exercise : group) {
                assertTrue(exercise.required("cases").size() >= 2, id);
                assertEquals(2, exercise.required("hints").size(), id);
                assertTrue(exercise.required("checks").size() >= 2, id);
                assertFalse(exercise.required("solution").asText().isBlank(), id);
            }
            String name = "Example" + number++;
            files.add(source(name, """
                    import java.io.*;
                    import java.util.*;
                    public class %s {
                        %s
                        public static void main(String[] args) throws Exception {
                            %s
                        }
                    }
                    """.formatted(name, lesson.path("members").asText(), lesson.required("code").asText())));
        }
        lessons.forEach(lesson -> lesson.required("related").forEach(id -> assertTrue(ids.contains(id.asText()), id.asText())));
        compile(files);
        for (int i = 0; i < files.size(); i++) {
            assertEquals(lessons.get(i).required("output").asText(), run("Example" + i), lessons.get(i).get("id").asText());
        }
    }

    @Test void projectReferenceHandlesDuplicateDemandAndIsolatedFailure() throws Exception {
        var project = source("ReservationLab", data("java-exercises.json").required("project").required("code").asText());
        var cases = source("Cases", """
                import java.io.IOException;
                import java.util.*;
                class Cases {
                    static void check(boolean condition) { if (!condition) throw new AssertionError(); }
                    public static void main(String[] args) throws Exception {
                        var initial = Map.of("A", 5, "B", 2);
                        var stock = new HashMap<>(initial);
                        var a2 = new ReservationLab.Line("A", 2);
                        var a3 = new ReservationLab.Line("A", 3);
                        var b1 = new ReservationLab.Line("B", 1);
                        var c1 = new ReservationLab.Line("C", 1);
                        var ok = ReservationLab.reserve(List.of(a2, a2, b1), stock, false);
                        check(ok.accepted() && ok.stock().equals(Map.of("A", 1, "B", 1)));
                        check(stock.equals(initial));
                        var shortage = ReservationLab.reserve(List.of(a3, a3), stock, false);
                        check(!shortage.accepted() && shortage.shortSku().equals("A") && shortage.stock().equals(initial));
                        var missing = ReservationLab.reserve(List.of(a2, c1), stock, false);
                        check(!missing.accepted() && missing.shortSku().equals("C") && stock.equals(initial));
                        try { ReservationLab.reserve(List.of(a2), stock, true); throw new AssertionError(); }
                        catch (IOException expected) { check(stock.equals(initial)); }
                        for (var bad : List.of(List.of(new ReservationLab.Line("A", 0)),
                                               List.of(new ReservationLab.Line("A", Integer.MAX_VALUE), a2))) {
                            try { ReservationLab.reserve(bad, stock, false); throw new AssertionError(); }
                            catch (IllegalArgumentException expected) { check(stock.equals(initial)); }
                        }
                        System.out.println("checked");
                    }
                }
                """);
        compile(List.of(project, cases));
        assertEquals("checked", run("Cases"));
    }

    private JsonNode data(String name) throws Exception {
        try (var stream = getClass().getResourceAsStream("/static/" + name)) {
            assertNotNull(stream, name);
            return mapper.readTree(stream);
        }
    }

    private Path source(String name, String code) throws Exception {
        return Files.writeString(output.resolve(name + ".java"), code);
    }

    private void compile(List<Path> sources) {
        var arguments = new ArrayList<>(List.of("--release", "21", "-encoding", "UTF-8", "-d", output.toString()));
        sources.forEach(path -> arguments.add(path.toString()));
        var errors = new ByteArrayOutputStream();
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, errors, arguments.toArray(String[]::new)),
                () -> errors.toString(StandardCharsets.UTF_8));
    }

    private String run(String name) throws Exception {
        Path java = Path.of(System.getProperty("java.home"), "bin", "java");
        var process = new ProcessBuilder(java.toString(), "-cp", output.toString(), name).redirectErrorStream(true).start();
        if (!process.waitFor(10, TimeUnit.SECONDS)) { process.destroyForcibly(); fail("Example exceeded time: " + name); }
        String result = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip().replace("\r\n", "\n");
        assertEquals(0, process.exitValue(), result);
        return result;
    }
}
