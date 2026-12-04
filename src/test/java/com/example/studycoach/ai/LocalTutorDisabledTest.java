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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LocalTutorDisabledTest {
    @Autowired MockMvc mvc;
    @MockitoBean OpenAiGateway gpt;
    @MockitoBean ClaudeGateway claude;

    @Test
    void defaultDisabledNoPaidFallback() throws Exception {
        mvc.perform(get("/api/local-ai/availability"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(false))
                .andExpect(jsonPath("$.model").value("qwen3:4b"));
        mvc.perform(post("/api/local-ai/explanations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"attemptId\":1}"))
                .andExpect(status().isServiceUnavailable());
        verify(gpt, never()).respond(anyString(), anyString());
        verify(claude, never()).respond(anyString(), anyString());
    }
}
