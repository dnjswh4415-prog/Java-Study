package com.example.studycoach.official;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Same-author development fixtures: expected IDs are NOT semantic accuracy or model evaluation. */
class OfficialRetrievalEvaluationTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final OfficialEvidenceService service = new OfficialEvidenceService(mapper);

    @Test void actualServiceChecksSixteenRegressionCasesIncludingServerScopeEligibility() throws Exception {
        var suite = mapper.readTree(Path.of("evaluation/v3-retrieval-regressions.json").toFile());
        assertTrue(suite.path("notIndependentBenchmark").asBoolean());
        assertEquals(16, suite.path("cases").size());
        for (var row : suite.path("cases")) {
            var result = service.search(row.path("query").asText(), null, 5);
            Set<String> ids = new HashSet<>(result.items().stream().map(OfficialEvidenceService.Hit::excerptId).toList());
            for (var id : row.path("include")) assertTrue(ids.contains(id.asText()), row.path("id").asText());
            for (var id : row.path("exclude")) assertFalse(ids.contains(id.asText()), row.path("id").asText());
            assertEquals(row.path("explanationAllowed").asBoolean(), result.explanationAllowed(), row.path("id").asText());
        }
    }

    @Test void actualServiceRecordsAllThirtyDevelopmentQueriesAndKeepsKnownMissVisible() throws Exception {
        var suite = mapper.readTree(Path.of("evaluation/v3-challenge-cases-v2.json").toFile());
        assertEquals("v3-excerpts-2", suite.path("corpusVersion").asText());
        assertTrue(suite.path("independence").asText().contains("NOT_INDEPENDENT"));
        assertEquals(30, suite.path("cases").size());
        var observations = new ArrayList<Map<String, Object>>();
        var unmet = new TreeSet<String>();
        for (var row : suite.path("cases")) {
            var result = service.search(row.path("query").asText(), null, 5);
            var ids = result.items().stream().map(OfficialEvidenceService.Hit::excerptId).toList();
            var expected = new ArrayList<String>();
            row.path("expectedIds").forEach(id -> expected.add(id.asText()));
            boolean matched = expected.isEmpty() ? ids.isEmpty() : ids.containsAll(expected);
            if (!matched) unmet.add(row.path("id").asText());
            observations.add(Map.of("id", row.path("id").asText(), "query", row.path("query").asText(),
                    "retrievedIds", ids, "expectedIds", expected, "editorialExpectationMet", matched,
                    "explanationAllowed", result.explanationAllowed()));
        }
        var report = Map.of("scope", "ACTUAL_SERVICE_DEVELOPMENT_FIXTURES_NOT_MODEL_QUALITY",
                "independentBenchmark", false, "semanticAccuracy", "NOT_SCORED", "modelCalls", 0,
                "observations", observations, "unmetEditorialExpectations", unmet);
        Files.createDirectories(Path.of("target"));
        mapper.writerWithDefaultPrettyPrinter().writeValue(Path.of("target/v3-actual-retrieval-evaluation.json").toFile(), report);
        assertEquals(Set.of("N02"), unmet, "Do not hide misses by changing the evaluation question");
    }

    @Test void extraTwelveCasesUseTheCurrentCorpusAndPreserveHumanReviewRequirements() throws Exception {
        var suite = mapper.readTree(Path.of("evaluation/v3-expanded-source-cases.json").toFile());
        assertEquals(12, suite.path("cases").size());
        assertEquals(service.catalog().corpusVersion(), suite.path("corpusVersion").asText());
        assertTrue(suite.path("independence").asText().contains("NOT_INDEPENDENT"));
        for (var row : suite.path("cases")) {
            var result = service.search(row.path("query").asText(), null, 5);
            assertFalse(row.path("humanGuidance").asText().isBlank());
            var ids = result.items().stream().map(OfficialEvidenceService.Hit::excerptId).toList();
            for (var expected : row.path("expectedIds")) assertTrue(ids.contains(expected.asText()), row.path("id").asText());
        }
        assertFalse(service.search("H2에서 COUNT null이 PostgreSQL과 같은가", null, 5).explanationAllowed());
    }
}
