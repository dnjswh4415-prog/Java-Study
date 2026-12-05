package com.example.studycoach.ai;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class OllamaClientTest {
    @Test
    void sendsOnlyNonStreamingLoopbackChatAndParsesDoneResponse() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://127.0.0.1:11434");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(once(), requestTo("http://127.0.0.1:11434/api/chat"))
                .andExpect(jsonPath("$.model").value("qwen3:8b"))
                .andExpect(jsonPath("$.stream").value(false))
                .andExpect(jsonPath("$.think").value(false))
                .andExpect(jsonPath("$.messages[1].content").value("학습자 답안"))
                .andRespond(withSuccess("{\"done\":true,\"message\":{\"content\":\"보충 설명\"}}", MediaType.APPLICATION_JSON));
        OllamaClient client = new OllamaClient(true, "qwen3:8b", builder.build());
        assertEquals("보충 설명", client.explain("시스템 안내", "학습자 답안"));
        server.verify();
    }

    @Test
    void badModelOrDisabledNeverMakesRequest() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://127.0.0.1:11434");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        OllamaClient client = new OllamaClient(false, "qwen3:8b", builder.build());
        assertFalse(client.ready());
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, assertThrows(ResponseStatusException.class,
                () -> client.explain("s", "u")).getStatusCode());
        server.verify();
    }

    @Test
    void courseChatRequestsJsonAndRejectsTruncatedResponses() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://127.0.0.1:11434");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(once(), requestTo("http://127.0.0.1:11434/api/chat"))
                .andExpect(jsonPath("$.format").value("json"))
                .andExpect(jsonPath("$.options.num_predict").value(1500))
                .andRespond(withSuccess("{\"done\":true,\"done_reason\":\"length\",\"message\":{\"content\":\"partial\"}}", MediaType.APPLICATION_JSON));
        OllamaClient client = new OllamaClient(true, "qwen3:4b", builder.build());
        assertEquals(HttpStatus.BAD_GATEWAY, assertThrows(ResponseStatusException.class,
                () -> client.explainCourse("s", "u")).getStatusCode());
        server.verify();
    }

    @Test
    void modelNotInstalledAndIncompleteOutputFailClosed() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://127.0.0.1:11434");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://127.0.0.1:11434/api/chat"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).body("sensitive server output"));
        server.expect(requestTo("http://127.0.0.1:11434/api/chat"))
                .andRespond(withSuccess("{\"done\":false,\"message\":{\"content\":\"partial\"}}", MediaType.APPLICATION_JSON));
        OllamaClient client = new OllamaClient(true, "qwen3:8b", builder.build());
        ResponseStatusException missing = assertThrows(ResponseStatusException.class, () -> client.explain("s", "u"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, missing.getStatusCode());
        assertFalse(missing.getReason().contains("sensitive"));
        assertEquals(HttpStatus.BAD_GATEWAY, assertThrows(ResponseStatusException.class,
                () -> client.explain("s", "u")).getStatusCode());
        server.verify();
    }
}
