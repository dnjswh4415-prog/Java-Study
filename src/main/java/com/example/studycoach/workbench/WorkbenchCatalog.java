package com.example.studycoach.workbench;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.util.List;
import java.util.Map;

@Component
public class WorkbenchCatalog {
    private final Catalog catalog;
    private final Map<String, List<TestCase>> tests;
    public WorkbenchCatalog(ObjectMapper mapper) throws IOException {
        try (var in = new ClassPathResource("workbench/catalog.json").getInputStream()) {
            catalog = mapper.readValue(in, Catalog.class);
        }
        try (var in = new ClassPathResource("workbench/tests.json").getInputStream()) {
            tests = mapper.readValue(in, new TypeReference<>() {});
        }
        for (Task task : catalog.tasks()) {
            if (suite(task.id()).size() != task.totalTests() || task.samples().isEmpty())
                throw new IllegalStateException("Invalid workbench test suite: " + task.id());
        }
    }
    // These prompts refer to the variables, inputs or call sites in their lesson.
    // Match both the node and the original question before enriching a saved session.
    private static final java.util.Set<String> PREDICTIONS = java.util.Set.of(
            "deep-references", "deep-numbers", "deep-flow", "deep-invariants",
            "deep-dispatch", "deep-equality", "deep-collections", "deep-generics",
            "deep-iteration", "deep-checked", "deep-resources", "deep-exception-boundaries",
            "advanced-jvm", "advanced-hashmap", "advanced-stream", "advanced-future");

    String predictionCode(String nodeId, String question) {
        if (!PREDICTIONS.contains(nodeId)) return null;
        return catalog.lessons().stream()
                .filter(l -> nodeId.equals(l.id()) && question.startsWith(l.checkQuestion()))
                .map(Lesson::example).findFirst().orElse(null);
    }

    public Catalog publicCatalog() { return catalog; }
    public Task task(long id) {
        return catalog.tasks().stream().filter(t -> t.id() == id).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "코딩 문제가 없습니다."));
    }
    public void requireLesson(String id) {
        if (catalog.lessons().stream().noneMatch(l -> l.id().equals(id)))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "개념서가 없습니다.");
    }
    public List<TestCase> suite(long id) { return tests.get(Long.toString(id)); }
    public record Catalog(List<Lesson> lessons, List<Task> tasks) {}
    public record Section(String title, String body) {}
    public record Lesson(String id, String topic, String title, String summary, List<String> goals,
                         List<Section> sections, String example, String output, String pitfall,
                         String checkQuestion, String checkAnswer, String sourceUrl, String sourceLabel,
                         long taskId, String revision) {}
    public record Task(long id, String lessonId, String language, String title, String description,
                       String starter, List<TestCase> samples, List<String> hints, int totalTests, String revision) {}
    public record TestCase(String fixture, String input, String expected) {}
}
