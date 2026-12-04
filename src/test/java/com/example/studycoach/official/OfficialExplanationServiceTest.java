package com.example.studycoach.official;

import com.example.studycoach.ai.OllamaClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class OfficialExplanationServiceTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final OfficialEvidenceService evidence = new OfficialEvidenceService(mapper);
    private final OllamaClient ollama = mock(OllamaClient.class);
    private final OfficialExplanationService service = new OfficialExplanationService(evidence, ollama, mapper);
    private static final String GOOD = """
            {"status":"EXPLAINED","statements":[{"text":"목록은 수정 불가이지만 원소는 가변일 수 있습니다.","excerptIds":["JAVA21-LIST-P1"]}]}
            """;
    private OfficialExplanationService.Request request(String query) {
        return new OfficialExplanationService.Request(query, null, "v3-excerpts-2", true);
    }
    @BeforeEach void ready() { when(ollama.ready()).thenReturn(true); when(ollama.model()).thenReturn("qwen3:4b"); }

    @Test void promptContainsOnlyServerRetrievedQuotesAndResponseHasServerProvenance() throws Exception {
        AtomicReference<String> prompt = new AtomicReference<>();
        when(ollama.explain(anyString(), anyString())).thenAnswer(call -> { prompt.set(call.getArgument(1)); return GOOD; });
        var result = service.explain(request("List.copyOf"));
        var input = mapper.readTree(prompt.get());
        assertEquals("List.copyOf", input.get("question").textValue());
        assertEquals(1, input.get("excerpts").size());
        assertEquals("JAVA21-LIST-P1", input.get("excerpts").get(0).get("excerptId").textValue());
        assertEquals(evidence.search("List.copyOf", null, 5).items().getFirst().quote(),
                input.get("excerpts").get(0).get("quote").textValue());
        assertFalse(prompt.get().contains("SPRING6212"));
        assertTrue(result.answerGenerated()); assertFalse(result.factVerified());
        assertEquals("RETRIEVED_IDS_ONLY", result.citationCheck());
        assertEquals(List.of("JAVA21-LIST-P1"), result.statements().getFirst().excerptIds());
        assertTrue(result.evidence().getFirst().sourceUrl().startsWith("https://docs.oracle.com/"));
        verify(ollama, times(1)).explain(anyString(), anyString());
        assertThrows(UnsupportedOperationException.class, () -> result.statements().clear());
    }

    @Test void consentVersionFilterAndEmptySearchFailBeforeAnyModelCall() {
        assertStatus(400, () -> service.explain(new OfficialExplanationService.Request("List.of", null, "v3-excerpts-2", false)));
        assertStatus(409, () -> service.explain(new OfficialExplanationService.Request("List.of", null, "old", true)));
        assertStatus(400, () -> service.explain(request("List.of\nnext")));
        assertStatus(422, () -> service.explain(request("우주선")));
        assertStatus(422, () -> service.explain(new OfficialExplanationService.Request("List.of", "PG17-GROUP", "v3-excerpts-2", true)));
        assertStatus(422, () -> service.explain(request("H2에서 인덱스가 몇 배 빨라져")));
        assertStatus(422, () -> service.explain(request("Python 리스트 컴프리헨션")));
        assertStatus(422, () -> service.explain(request("인덱스 펀드 수익률")));
        verify(ollama, never()).ready(); verify(ollama, never()).explain(anyString(), anyString());
    }

    @Test void previousCorpusVersionIsRejectedBeforeModelCall() {
        assertStatus(409, () -> service.explain(new OfficialExplanationService.Request("List.of", null, "v3-excerpts-1", true)));
        verifyNoInteractions(ollama);
    }
    @Test void disabledBusyAndConnectionFailureNeverTriggerRetryOrFallback() {
        when(ollama.ready()).thenReturn(false);
        assertStatus(503, () -> service.explain(request("List.of")));
        verify(ollama, never()).explain(anyString(), anyString());
        when(ollama.ready()).thenReturn(true);
        when(ollama.explain(anyString(), anyString())).thenThrow(new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "busy"));
        assertStatus(429, () -> service.explain(request("List.of")));
        verify(ollama, times(1)).explain(anyString(), anyString());
        doThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "offline")).when(ollama).explain(anyString(), anyString());
        assertStatus(503, () -> service.explain(request("List.of")));
        verify(ollama, times(2)).explain(anyString(), anyString());
    }

    @Test void modelCanDeclineInsteadOfInventingExplanation() {
        when(ollama.explain(anyString(), anyString())).thenReturn("{\"status\":\"INSUFFICIENT_EVIDENCE\",\"statements\":[]}");
        var result = service.explain(request("List.of"));
        assertEquals("INSUFFICIENT_EVIDENCE", result.status()); assertTrue(result.statements().isEmpty());
        assertFalse(result.answerGenerated()); assertFalse(result.factVerified());
        assertEquals("NOT_APPLICABLE", result.citationCheck());
    }

    @Test void existingButUnretrievedIdIsRejectedAndModelBodyIsNotExposed() {
        when(ollama.explain(anyString(), anyString())).thenReturn(GOOD.replace("JAVA21-LIST-P1", "SPRING6212-TX-P1"));
        var error = assertThrows(ResponseStatusException.class, () -> service.explain(request("List.of")));
        assertEquals(502, error.getStatusCode().value());
        assertFalse(error.getReason().contains("SPRING6212"));
        verify(ollama, times(1)).explain(anyString(), anyString());
    }

    @Test void validCitationIdDoesNotCertifyTheTruthOfAStatement() {
        // A deliberate false statement documents the limit of structural validation, NOT a good answer.
        when(ollama.explain(anyString(), anyString())).thenReturn(GOOD.replace("목록은 수정 불가이지만 원소는 가변일 수 있습니다.", "이 리스트는 항상 모든 수정을 허용합니다."));
        var result = service.explain(request("List.of"));
        assertFalse(result.factVerified());
        assertTrue(result.limitation().contains("틀린 설명일 수 있습니다"));
        assertEquals("RETRIEVED_IDS_ONLY", result.citationCheck());
    }

    static Stream<String> invalidOutputs() {
        String row = "{\"text\":\"설명\",\"excerptIds\":[\"JAVA21-LIST-P1\"]}";
        return Stream.of("", "not json", "null", "[]", "{}", "```json\n" + GOOD + "```", GOOD + " {}",
                GOOD.replace("\"status\":\"EXPLAINED\"", "\"status\":\"EXPLAINED\",\"status\":\"EXPLAINED\""),
                GOOD.replace("JAVA21-LIST-P1", "INVENTED"),
                GOOD.replace("[\"JAVA21-LIST-P1\"]", "[]"),
                GOOD.replace("[\"JAVA21-LIST-P1\"]", "[\"JAVA21-LIST-P1\",\"JAVA21-LIST-P1\"]"),
                GOOD.replace("[\"JAVA21-LIST-P1\"]", "[null]"),
                GOOD.replace("목록은 수정 불가이지만 원소는 가변일 수 있습니다.", " "),
                GOOD.replace("목록은 수정 불가이지만 원소는 가변일 수 있습니다.", "x".repeat(701)),
                GOOD.replace("목록은 수정 불가이지만 원소는 가변일 수 있습니다.", "bad\\nparagraph"),
                GOOD.replace("\"text\":", "\"url\":\"https://evil.invalid\",\"text\":"),
                "{\"status\":\"EXPLAINED\",\"statements\":[]}",
                "{\"status\":\"INSUFFICIENT_EVIDENCE\",\"statements\":[" + row + "]}",
                "{\"status\":\"EXPLAINED\",\"statements\":[" + String.join(",", java.util.Collections.nCopies(5, row)) + "]}",
                "x".repeat(4001));
    }
    @ParameterizedTest @MethodSource("invalidOutputs")
    void malformedOrUnresolvedCitationsFailClosedWithoutRepairRetry(String raw) {
        when(ollama.explain(anyString(), anyString())).thenReturn(raw);
        assertStatus(502, () -> service.explain(request("List.of")));
        verify(ollama, times(1)).explain(anyString(), anyString());
    }
    private static void assertStatus(int expected, Runnable action) {
        assertEquals(expected, assertThrows(ResponseStatusException.class, action::run).getStatusCode().value());
    }
}
