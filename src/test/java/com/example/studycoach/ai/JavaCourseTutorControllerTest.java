package com.example.studycoach.ai;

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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class JavaCourseTutorControllerTest {
    private static final String BASE = "/api/java-course/tutor";
    private static final String QUESTION = "가변 키를 넣고 바꾸면 왜 조회가 안 되나요?";
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean OllamaClient ollama;
    @MockitoBean OpenAiGateway openAi;
    @MockitoBean ClaudeGateway claude;

    @Test void disabledInvalidAndUnknownRequestsDoNotAskOrSave() throws Exception {
        mvc.perform(get(BASE + "/status")).andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(false));
        ask("equality", "   ").andExpect(status().isBadRequest());
        ask("missing", QUESTION).andExpect(status().isNotFound());
        ask("equality", QUESTION).andExpect(status().isServiceUnavailable());
        verify(ollama, never()).explainCourse(anyString(), anyString());
        verifyNoInteractions(openAi, claude);
        assertEquals(0, saved());
    }

    @Test void optedInReplyUsesCourseEvidenceAndCanBeReadFromItsHistory() throws Exception {
        when(ollama.ready()).thenReturn(true);
        when(ollama.model()).thenReturn("qwen3:4b");
        when(ollama.explainCourse(anyString(), anyString())).thenReturn("""
                {"scope":"in_scope","conclusion":"해시가 바뀔 수 있어요.","reason":"삽입과 조회의 기준을 비교하세요.",
                 "example":"가변 키 A를 B로 변경해요.","code":"record Sku(String id) {}",
                 "application":"상품 ID는 불변 값으로 두세요.","limits":"변경 뒤 결과는 명세가 보장하지 않아요."}
                """);
        ask("equality", QUESTION).andExpect(status().isOk())
                .andExpect(jsonPath("$.answer.conclusion").value("해시가 바뀔 수 있어요."));
        verify(ollama).explainCourse(contains("명세"), contains("record Sku"));
        mvc.perform(get(BASE + "/history").param("lessonId", "equality")).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$[0].question").value(QUESTION))
                .andExpect(jsonPath("$[0].answer.code").value("record Sku(String id) {}"));
        mvc.perform(get(BASE + "/history").param("lessonId", "numbers")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        assertEquals(1, saved());
        verifyNoInteractions(openAi, claude);
    }

    @Test void badOrOutOfScopeModelRepliesAreNotSaved() throws Exception {
        when(ollama.ready()).thenReturn(true);
        when(ollama.explainCourse(anyString(), anyString())).thenReturn("not JSON", "{\"scope\":\"in_scope\"}",
                "{\"scope\":\"out_of_scope\"}");
        ask("equality", QUESTION).andExpect(status().isBadGateway());
        ask("equality", QUESTION).andExpect(status().isBadGateway());
        ask("equality", QUESTION).andExpect(status().isUnprocessableEntity());
        assertEquals(0, saved());
        verifyNoInteractions(openAi, claude);
    }

    private org.springframework.test.web.servlet.ResultActions ask(String id, String question) throws Exception {
        return mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                .content("{\"lessonId\":\"" + id + "\",\"question\":\"" + question + "\"}"));
    }

    private int saved() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM java_course_tutor_messages", Integer.class);
    }
}
