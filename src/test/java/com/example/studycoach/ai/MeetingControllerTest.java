package com.example.studycoach.ai;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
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
@Transactional
class MeetingControllerTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean OpenAiGateway gpt;
    @MockitoBean ClaudeGateway claude;

    private static final String REQUEST = "{\"conceptId\":101,\"question\":\"오버로딩을 실무에서 언제 쓰나요?\",\"consentToExternalAI\":true}";

    @Test
    void runsExactlyTwoProvidersInOrderPersistsAndShowsLimit() throws Exception {
        when(gpt.ready()).thenReturn(true);
        when(claude.ready()).thenReturn(true);
        when(gpt.respond(anyString(), anyString())).thenReturn(
                "오버로딩은 매개변수 목록에 따라 같은 이름의 메서드를 사용할 때 유용합니다. [CARD:101]",
                "입력 타입별 이름을 통일할 수 있습니다. 카드가 말하지 않는 점은 확인이 필요합니다. [CARD:101]");
        when(claude.respond(anyString(), anyString())).thenReturn(
                "반환 타입만 바꾸면 안 된다는 점을 더 강조하세요.",
                "PASS\n카드 101의 주장과 일치하며 반론을 반영했습니다.");
        mvc.perform(get("/api/ai/meetings/availability"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.remaining").value(5));
        mvc.perform(post("/api/ai/meetings").contentType(MediaType.APPLICATION_JSON).content(REQUEST))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.gptTutor").isNotEmpty())
                .andExpect(jsonPath("$.claudeCritique").isNotEmpty())
                .andExpect(jsonPath("$.sourceSnapshot").value(org.hamcrest.Matchers.containsString("[CARD:101]")))
                .andExpect(jsonPath("$.verdict").value("MODEL_REVIEW_PASSED"));
        var order = inOrder(gpt, claude);
        order.verify(gpt).respond(anyString(), anyString());
        order.verify(claude).respond(anyString(), anyString());
        order.verify(gpt).respond(anyString(), anyString());
        order.verify(claude).respond(anyString(), anyString());
        mvc.perform(get("/api/ai/meetings?limit=1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].conceptId").value(101));
        mvc.perform(get("/api/ai/meetings/availability"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.remaining").value(4));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM ai_meetings", Integer.class));
    }

    @Test
    void consentAndConfigurationAreRequiredWithoutAnyProviderCall() throws Exception {
        mvc.perform(post("/api/ai/meetings").contentType(MediaType.APPLICATION_JSON)
                .content("{\"conceptId\":101,\"question\":\"오버로딩의 장점이 무엇인가요?\",\"consentToExternalAI\":false}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/ai/meetings").contentType(MediaType.APPLICATION_JSON).content(REQUEST))
                .andExpect(status().isServiceUnavailable());
        verify(gpt, never()).respond(anyString(), anyString());
        verify(claude, never()).respond(anyString(), anyString());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM ai_meeting_requests", Integer.class));
    }

    @Test
    void failureConsumesReservedRequestButCannotPersistPartialMeeting() throws Exception {
        when(gpt.ready()).thenReturn(true);
        when(claude.ready()).thenReturn(true);
        when(gpt.respond(anyString(), anyString())).thenReturn("설명 [CARD:101]");
        when(claude.respond(anyString(), anyString())).thenThrow(
                new ResponseStatusException(HttpStatus.BAD_GATEWAY, "검토 요청 실패"));
        mvc.perform(post("/api/ai/meetings").contentType(MediaType.APPLICATION_JSON).content(REQUEST))
                .andExpect(status().isBadGateway());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM ai_meeting_requests", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM ai_meetings", Integer.class));
    }

    @Test
    void aReviewerPassWithoutCardCitationIsNotPresentedAsVerified() throws Exception {
        when(gpt.ready()).thenReturn(true);
        when(claude.ready()).thenReturn(true);
        when(gpt.respond(anyString(), anyString())).thenReturn("설명", "수정 설명");
        when(claude.respond(anyString(), anyString())).thenReturn("검토", "PASS\n검토했다고 주장함");
        mvc.perform(post("/api/ai/meetings").contentType(MediaType.APPLICATION_JSON).content(REQUEST))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.verdict").value("NEEDS_HUMAN_REVIEW"));
    }

    @Test
    void invalidConceptAndDailyLimitDoNotCallProviders() throws Exception {
        when(gpt.ready()).thenReturn(true);
        when(claude.ready()).thenReturn(true);
        mvc.perform(post("/api/ai/meetings").contentType(MediaType.APPLICATION_JSON)
                .content("{\"conceptId\":9999,\"question\":\"알 수 없는 주제의 개념이란?\",\"consentToExternalAI\":true}"))
                .andExpect(status().isNotFound());
        for (int i = 0; i < 5; i++) jdbc.update("INSERT INTO ai_meeting_requests DEFAULT VALUES");
        mvc.perform(post("/api/ai/meetings").contentType(MediaType.APPLICATION_JSON).content(REQUEST))
                .andExpect(status().isTooManyRequests());
        verify(gpt, never()).respond(anyString(), anyString());
        assertEquals(5, jdbc.queryForObject("SELECT COUNT(*) FROM ai_meeting_requests", Integer.class));
        mvc.perform(get("/api/ai/meetings/999")).andExpect(status().isNotFound());
    }
}
