package com.example.studycoach.official;

import com.example.studycoach.RecallService;
import com.example.studycoach.ai.ClaudeGateway;
import com.example.studycoach.ai.OllamaClient;
import com.example.studycoach.ai.OpenAiGateway;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class OfficialExplanationControllerTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired RecallService recall;
    @Autowired ObjectMapper mapper;
    @MockitoBean OllamaClient ollama;
    @MockitoBean OpenAiGateway gpt;
    @MockitoBean ClaudeGateway claude;
    private static final String GOOD = "{\"status\":\"EXPLAINED\",\"statements\":[{\"text\":\"목록 수정은 허용하지 않습니다.\",\"excerptIds\":[\"JAVA21-LIST-P1\"]}]}";
    private Map<String, Object> request() {
        var body = new LinkedHashMap<String, Object>();
        body.put("query", "List.of"); body.put("corpusVersion", "v3-excerpts-2"); body.put("localConsent", true);
        return body;
    }
    private Map<String, List<Map<String,Object>>> snapshot() {
        var result = new LinkedHashMap<String, List<Map<String,Object>>>();
        for (String table : List.of("recall_sessions", "recall_review_schedules", "attempts", "review_schedules", "diagnostic_sessions"))
            result.put(table, jdbc.queryForList("SELECT * FROM " + table));
        return result;
    }

    @Test void explicitPostUsesOnlyOllamaAndKeepsExistingNonemptyLearningRowsUnchanged() throws Exception {
        long id = recall.start(1003).id(); recall.submit(id, "기존 인출 답변"); recall.assess(id, RecallService.Rating.GOOD);
        jdbc.update("INSERT INTO attempts(question_id,selected_choice,is_correct,learner_reason) VALUES(103,1,TRUE,'keep')");
        var before = snapshot();
        when(ollama.ready()).thenReturn(true); when(ollama.model()).thenReturn("qwen3:4b");
        when(ollama.explain(anyString(), anyString())).thenReturn(GOOD);
        mvc.perform(post("/api/v3/evidence/explain").contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(request())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.factVerified").value(false))
                .andExpect(jsonPath("$.answerGenerated").value(true)).andExpect(jsonPath("$.citationCheck").value("RETRIEVED_IDS_ONLY"))
                .andExpect(jsonPath("$.statements[0].excerptIds[0]").value("JAVA21-LIST-P1"))
                .andExpect(jsonPath("$.evidence[0].documentVersion").value("Java SE 21"));
        assertEquals(before, snapshot());
        verify(ollama, times(1)).explain(anyString(), anyString()); verifyNoInteractions(gpt, claude);
    }

    @Test void missingConsentInvalidQueryUnknownFilterStaleVersionAndAbsentScopeDoNotCallModel() throws Exception {
        for (var field : List.of("localConsent", "query", "corpusVersion")) {
            var body = request(); body.remove(field);
            mvc.perform(post("/api/v3/evidence/explain").contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body)))
                    .andExpect(status().isBadRequest());
        }
        var body = request(); body.put("localConsent", false); expect(body, 400);
        body = request(); body.put("query", "x".repeat(161)); expect(body, 400);
        body = request(); body.put("query", "List.of\nnext"); expect(body, 400);
        body = request(); body.put("sourceId", "bad"); expect(body, 400);
        body = request(); body.put("corpusVersion", "old"); expect(body, 409);
        body = request(); body.put("corpusVersion", "v3-excerpts-1"); expect(body, 409);
        body = request(); body.put("query", "H2에서 인덱스가 몇 배 빨라져"); expect(body, 422);
        body = request(); body.put("query", "Python 리스트 컴프리헨션"); expect(body, 422);
        body = request(); body.put("query", "인덱스 펀드 수익률"); expect(body, 422);
        body = request(); body.put("query", "우주선"); expect(body, 422);
        body = request(); body.put("sourceId", "PG17-GROUP"); expect(body, 422);
        verifyNoInteractions(ollama, gpt, claude);
    }

    @Test void disabledMalformedAndDeclinedResponsesHaveNoPaidFallbackOrLearningWrites() throws Exception {
        var before = snapshot();
        expect(request(), 503); verify(ollama, never()).explain(anyString(), anyString());
        when(ollama.ready()).thenReturn(true);
        when(ollama.explain(anyString(), anyString())).thenReturn(GOOD.replace("JAVA21-LIST-P1", "INVENTED"));
        expect(request(), 502);
        when(ollama.explain(anyString(), anyString())).thenReturn("{\"status\":\"INSUFFICIENT_EVIDENCE\",\"statements\":[]}");
        mvc.perform(post("/api/v3/evidence/explain").contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(request())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("INSUFFICIENT_EVIDENCE"))
                .andExpect(jsonPath("$.answerGenerated").value(false)).andExpect(jsonPath("$.factVerified").value(false));
        assertEquals(before, snapshot()); verifyNoInteractions(gpt, claude);
    }
    private void expect(Map<String,Object> body, int statusCode) throws Exception {
        mvc.perform(post("/api/v3/evidence/explain").contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body)))
                .andExpect(status().is(statusCode));
    }
}
