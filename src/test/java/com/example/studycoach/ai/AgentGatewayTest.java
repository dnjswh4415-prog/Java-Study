package com.example.studycoach.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AgentGatewayTest {
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void gptRequestsDoNotStoreRemoteResponsesAndIgnoreNonTextBlocks() throws Exception {
        assertEquals(false, OpenAiGateway.request("gpt-test", "규칙", "질문").get("store"));
        String output = """
                {"status":"completed","output":[{"type":"reasoning","content":[]},
                {"type":"message","content":[{"type":"output_text","text":"학습 답변"}]}]}
                """;
        assertEquals("학습 답변", OpenAiGateway.parseResponse(json.readTree(output)));
        assertThrows(ResponseStatusException.class,
                () -> OpenAiGateway.parseResponse(json.readTree("{\"status\":\"incomplete\"}")));
        assertFalse(new OpenAiGateway("", "").ready());
    }

    @Test
    void claudeRejectsTruncatedResponsesAndParsesText() throws Exception {
        String output = """
                {"stop_reason":"end_turn","content":[{"type":"text","text":"반론"}]}
                """;
        assertEquals("반론", ClaudeGateway.parseResponse(json.readTree(output)));
        assertThrows(ResponseStatusException.class,
                () -> ClaudeGateway.parseResponse(json.readTree("{\"stop_reason\":\"max_tokens\",\"content\":[]}")));
        assertFalse(new ClaudeGateway("", "").ready());
    }
}
