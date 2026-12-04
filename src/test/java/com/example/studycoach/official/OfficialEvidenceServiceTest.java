package com.example.studycoach.official;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

class OfficialEvidenceServiceTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final OfficialEvidenceService service = new OfficialEvidenceService(mapper);

    @Test void corpusHasEightVersionedSourcesAndTwelveHashedShortExcerpts() {
        var catalog = service.catalog();
        assertEquals("v3-excerpts-2", catalog.corpusVersion());
        assertEquals(8, catalog.sources().size());
        assertEquals(12, catalog.excerptCount());
        for (var source : catalog.sources()) {
            assertEquals("2026-12-04", source.retrievedOn());
            assertFalse(source.versionNote().isBlank());
            assertFalse(source.attribution().isBlank());
        }
        var result = service.search("리스트 롤백 HAVING 인덱스", null, 10);
        assertEquals(5, result.totalMatches());
        for (var hit : result.items()) {
            assertEquals(OfficialEvidenceService.sha256(hit.quote()), hit.textSha256());
            assertFalse(hit.locator().isBlank());
        }
        assertFalse(result.answerGenerated());
        assertEquals("CURATED_ALIAS_INDEX_V2", result.retrievalMethod());
        assertThrows(UnsupportedOperationException.class, () -> catalog.sources().clear());
    }

    // Fixed editorial regression fixtures, NOT a held-out semantic retrieval benchmark.
    @ParameterizedTest
    @CsvSource({"List.of 수정 불가,JAVA21-LIST-P1", "LIST.COPYOF 원소,JAVA21-LIST-P1",
            "가변 원소는 공유되나요,JAVA21-LIST-P1", "런타임 예외의 기본 규칙,SPRING6212-TX-P1",
            "RuntimeException,SPRING6212-TX-P1", "체크 예외 롤백,SPRING6212-TX-P2",
            "checked exception,SPRING6212-TX-P2", "HAVING 역할,PG17-GROUP-P1",
            "그룹 합계 필터,PG17-GROUP-P1", "WHERE와 HAVING,PG17-GROUP-P1",
            "복합 인덱스 선두 열,PG17-MULTICOLUMN-P1", "B-tree leading,PG17-MULTICOLUMN-P1"})
    void regressionQueryRanksExpectedParagraphFirst(String query, String expected) {
        assertEquals(expected, service.search(query, null, 5).items().getFirst().excerptId());
    }

    @ParameterizedTest
    @ValueSource(strings = {"우주선 엔진", "Java 메모리 모델", "Qualifier", "H2 설정", "playlist", "somewhere", "spring", "postgresql"})
    void absentScopeReturnsNoExcerptAndNoInventedAnswer(String query) {
        var result = service.search(query, null, 5);
        assertEquals(0, result.totalMatches());
        assertTrue(result.items().isEmpty());
        assertFalse(result.answerGenerated());
    }

    @Test void filterLimitAndTiesAreDeterministicWithoutConfidenceClaims() {
        assertTrue(service.search("List.of", "PG17-GROUP", 5).items().isEmpty());
        var limited = service.search("롤백", null, 1);
        assertEquals(2, limited.totalMatches());
        assertEquals(1, limited.items().size());
        assertEquals("SPRING6212-TX-P1", limited.items().getFirst().excerptId());
        assertEquals(limited, service.search("롤백", null, 1));
    }

    @ParameterizedTest
    @CsvSource({"List.copyOf는 수정 가능한가,JAVA21-LIST-P1", "HAVING과 WHERE가 다른가,PG17-GROUP-P1",
            "생성자 주입,SPRING6212-DI-P1", "테스트 대역,SPRING6212-DI-P2",
            "self-invocation은 왜 안 되나,SPRING6212-TXPROXY-P1", "COUNT null,PG17-COUNT-P2",
            "외래키 null,PG17-FK-P2"})
    void expandedSourcesAndKoreanParticlesRetrieveExpectedExcerpt(String query, String expected) {
        var result = service.search(query, null, 10);
        assertTrue(result.items().stream().anyMatch(hit -> hit.excerptId().equals(expected)));
        assertTrue(result.explanationAllowed());
    }
    @ParameterizedTest @ValueSource(strings = {"Python 리스트 컴프리헨션", "인덱스 펀드 수익률", "음악 앱 리스트", "자바스크립트 리스트"})
    void explicitOutOfScopeHintsReturnNoEvidenceOrGenerationEligibility(String query) {
        var result = service.search(query, null, 5);
        assertTrue(result.items().isEmpty()); assertFalse(result.explanationAllowed());
        assertFalse(result.scopeNotice().isBlank());
        assertTrue(service.search(query, "JAVA21-LIST", 5).items().isEmpty());
    }
    @Test void h2CanShowPostgresEvidenceButCannotAuthorizeAnExplanation() {
        var result = service.search("H2에서 인덱스가 몇 배 빨라져", null, 5);
        assertFalse(result.items().isEmpty()); assertFalse(result.explanationAllowed());
        assertTrue(result.scopeNotice().contains("PostgreSQL 17"));
    }
    @Test void invalidInputsFailBeforeRetrieval() {
        for (String query : new String[]{"", "  ", "x".repeat(161), "인덱스\n다음", "!!!"})
            assertEquals(400, assertThrows(ResponseStatusException.class, () -> service.search(query, null, 5)).getStatusCode().value());
        assertThrows(ResponseStatusException.class, () -> service.search(null, null, 5));
        assertThrows(ResponseStatusException.class, () -> service.search("인덱스", "https://example.com", 5));
        assertThrows(ResponseStatusException.class, () -> service.search("인덱스", null, 0));
        assertThrows(ResponseStatusException.class, () -> service.search("인덱스", null, 11));
    }

    @Test void corruptHashSourceVersionAndDuplicateIdFailClosed() throws Exception {
        ObjectNode tree = tree();
        paragraph(tree).put("quote", "An altered quotation with an unchanged hash.");
        assertInvalid(tree);
        tree = tree(); document(tree).put("sourceUrl", "http://127.0.0.1/admin"); assertInvalid(tree);
        tree = tree(); document(tree).put("documentVersion", "Java SE 25"); assertInvalid(tree);
        tree = tree(); document(tree).withArray("paragraphs").add(paragraph(tree).deepCopy()); assertInvalid(tree);
        tree = tree(); paragraph(tree).put("textSha256", "0".repeat(64)); assertInvalid(tree);
    }
    private ObjectNode tree() throws Exception {
        try (var stream = new ClassPathResource("official-evidence/corpus.json").getInputStream()) {
            return (ObjectNode) mapper.readTree(stream);
        }
    }
    private static ObjectNode document(ObjectNode tree) { return (ObjectNode) tree.withArray("documents").get(0); }
    private static ObjectNode paragraph(ObjectNode tree) { return (ObjectNode) document(tree).withArray("paragraphs").get(0); }
    private void assertInvalid(ObjectNode tree) throws Exception {
        var corpus = mapper.treeToValue(tree, OfficialEvidenceService.Corpus.class);
        assertThrows(IllegalStateException.class, () -> new OfficialEvidenceService(corpus));
    }
}
