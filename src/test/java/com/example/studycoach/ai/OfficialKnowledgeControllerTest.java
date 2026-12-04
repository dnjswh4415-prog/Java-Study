package com.example.studycoach.ai;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OfficialKnowledgeControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean OllamaClient ollama;
    @MockitoBean OpenAiGateway gpt;
    @MockitoBean ClaudeGateway claude;

    @Test void searchReturnsOnlyAllowlistedSourcesAndNoUnverifiedAnswer() throws Exception {
        mvc.perform(get("/api/knowledge/search?query=인덱스"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value("PG17-INDEX"))
                .andExpect(jsonPath("$[0].url").value("https://www.postgresql.org/docs/17/indexes.html"));
        mvc.perform(get("/api/knowledge/search?query=우주선"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(post("/api/knowledge/explain").contentType(MediaType.APPLICATION_JSON)
                .content("{\"query\":\"우주선 엔진\"}"))
                .andExpect(status().isUnprocessableEntity());
        verify(ollama, never()).explain(anyString(), anyString());
        verify(gpt, never()).respond(anyString(), anyString());
        verify(claude, never()).respond(anyString(), anyString());
    }

    @Test void optInOllamaReceivesCuratedContextNeverPaidProvider() throws Exception {
        when(ollama.ready()).thenReturn(true);
        when(ollama.model()).thenReturn("qwen3:4b");
        when(ollama.explain(anyString(), anyString())).thenReturn("인덱스는 특정 검색을 도울 수 있습니다.");
        mvc.perform(post("/api/knowledge/explain").contentType(MediaType.APPLICATION_JSON)
                .content("{\"query\":\"인덱스 성능\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.factVerified").value(false))
                .andExpect(jsonPath("$.model").value("qwen3:4b"))
                .andExpect(jsonPath("$.sources[0].id").value("PG17-INDEX"));
        verify(ollama).explain(anyString(), contains("PG17-INDEX"));
        verify(gpt, never()).respond(anyString(), anyString());
        verify(claude, never()).respond(anyString(), anyString());
    }

    @Test void disabledLocalModelFailsClosed() throws Exception {
        mvc.perform(post("/api/knowledge/explain").contentType(MediaType.APPLICATION_JSON)
                .content("{\"query\":\"List.of\"}"))
                .andExpect(status().isServiceUnavailable());
        verify(ollama, never()).explain(anyString(), anyString());
    }
}
