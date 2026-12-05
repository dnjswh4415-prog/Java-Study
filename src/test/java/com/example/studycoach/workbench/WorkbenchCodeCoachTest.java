package com.example.studycoach.workbench;

import com.example.studycoach.ai.OllamaClient;
import com.example.studycoach.grader.DockerSandbox;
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
import java.util.Map;
import java.util.HashMap;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class WorkbenchCodeCoachTest {
    static final String BASE="/api/workbench/coach";
    static final String CODE="public class Main { public static void main(String[] a) { System.out.println(1); } }";
    static final String ANSWER="""
        {"observation":"정적 검토","reason":"값을 비교하는 위치를 확인","whyLearn":"참조와 값 구별",
         "whyUse":"문자열 값 비교의 계약","backend":"상품 코드 비교","aiEra":"AI가 생성한 비교 코드를 경계 테스트로 확인",
         "nextStep":"두 입력을 다르게 바꾸어 직접 실행","transferQuestion":"null이 들어오면?",
         "limits":"실제 성능이나 전체 입력은 확인하지 않음"}
        """;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired WorkbenchCoachEvidence evidence;
    @MockitoBean OllamaClient ollama;
    @MockitoBean DockerSandbox sandbox;

    Map<String,Object> request() {
        return new HashMap<>(Map.of("taskId",1101,"code",CODE,"mode","hint",
                "question","왜 이 방법을 쓰나요?","consentToLocalAI",true));
    }
    org.springframework.test.web.servlet.ResultActions ask(Map<String,Object> body) throws Exception {
        return mvc.perform(post(BASE+"/review").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body)));
    }
    void ready() {
        when(ollama.ready()).thenReturn(true);
        when(ollama.model()).thenReturn("qwen3:4b");
        when(ollama.explainCourse(anyString(),anyString())).thenReturn(ANSWER);
    }
    @Test void optInAndValidationBeforeAnyModelCall() throws Exception {
        mvc.perform(get(BASE+"/status")).andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(false));
        var body=request(); body.put("consentToLocalAI",false);
        ask(body).andExpect(status().isBadRequest());
        body.put("consentToLocalAI",true); body.put("code","가".repeat(1800));
        ask(body).andExpect(status().isBadRequest());
        body.put("code",CODE); body.put("taskId",999);
        ask(body).andExpect(status().isNotFound());
        body.put("taskId",1101);
        ask(body).andExpect(status().isServiceUnavailable());
        verify(ollama,never()).explainCourse(anyString(),anyString());
        verifyNoInteractions(sandbox);
    }
    @Test void draftReviewIncludesLearningPurposeAndDoesNotGradeOrWrite() throws Exception {
        ready();
        int before=jdbc.queryForObject("SELECT COUNT(*) FROM workbench_submissions",Integer.class);
        ask(request()).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
                .andExpect(jsonPath("$.answer.whyLearn").value("참조와 값 구별"))
                .andExpect(jsonPath("$.answer.aiEra").isString())
                .andExpect(jsonPath("$.serverObservation").doesNotExist());
        verify(ollama).explainCourse(contains("왜 배우는지"),contains("정적 검토만"));
        verifyNoInteractions(sandbox);
        assertEquals(before,jdbc.queryForObject("SELECT COUNT(*) FROM workbench_submissions",Integer.class));
    }
    @Test void realSampleReceiptIsBoundToCodeAndTask() throws Exception {
        ready(); when(sandbox.enabled()).thenReturn(true);
        when(sandbox.run(any(),anyString(),anyString(),anyString())).thenReturn(new DockerSandbox.RunResult(1,"compile error"));
        String result=mvc.perform(post("/api/workbench/tasks/1101/run").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("code",CODE)))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token=mapper.readTree(result).required("coachEvidence").asText();
        var body=request(); body.put("evidenceToken",token);
        ask(body).andExpect(status().isOk()).andExpect(jsonPath("$.serverObservation.kind").value("sample"))
                .andExpect(jsonPath("$.serverObservation.feedback").value(org.hamcrest.Matchers.containsString("compile error")));
        verify(ollama).explainCourse(anyString(),contains("compile error"));
        body.put("code",CODE+" "); ask(body).andExpect(status().isConflict());
        body.put("code",CODE); body.put("taskId",1102); ask(body).andExpect(status().isConflict());
        verify(ollama,times(1)).explainCourse(anyString(),anyString());
    }
    @Test void privateSubmissionOutputIsNotGivenToModelAndInvalidReceiptsRejected() throws Exception {
        ready();
        var body=request(); body.put("evidenceToken",evidence.issue(1101,CODE,true,1,4,"테스트 2 실행 오류: PRIVATE_SENTINEL"));
        ask(body).andExpect(status().isOk()).andExpect(jsonPath("$.serverObservation.kind").value("submission"));
        var capture=org.mockito.ArgumentCaptor.forClass(String.class);
        verify(ollama).explainCourse(anyString(),capture.capture());
        assertFalse(capture.getValue().contains("PRIVATE_SENTINEL"));
        body.put("evidenceToken","fake");
        ask(body).andExpect(status().isConflict());
    }
    @Test void knownCloudModelNameIsRefusedBeforeCall() throws Exception {
        ready(); when(ollama.model()).thenReturn("example:cloud");
        ask(request()).andExpect(status().isServiceUnavailable());
        verify(ollama,never()).explainCourse(anyString(),anyString());
    }
    @Test void reviewModeUsesH2ScopeAndNeverRunsSqlOrGrades() throws Exception {
        ready();
        var body=request(); body.put("taskId",2101); body.put("mode","review");
        body.put("code","SELECT department, COUNT(*) FROM employees GROUP BY department");
        ask(body).andExpect(status().isOk()).andExpect(jsonPath("$.answer.whyUse").isString());
        var capture=org.mockito.ArgumentCaptor.forClass(String.class);
        verify(ollama).explainCourse(contains("H2와 MySQL"),capture.capture());
        var prompt=mapper.readTree(capture.getValue());
        assertEquals("review",prompt.path("mode").asText());
        assertTrue(prompt.path("language").asText().contains("MySQL 아님"));
        verifyNoInteractions(sandbox);
    }
    @Test void evidenceCacheIsBoundedAndEvictsOldestReceipt() {
        var cache=new WorkbenchCoachEvidence();
        String first=cache.issue(1101,CODE,false,0,2,"sample error");
        String last=first;
        for(int i=0;i<128;i++) last=cache.issue(1101,CODE,false,1,2,"sample result");
        assertThrows(org.springframework.web.server.ResponseStatusException.class,()->cache.require(first,1101,CODE));
        assertEquals(1,cache.require(last,1101,CODE).passedTests());
    }
    @Test void incompleteAndNonJsonRepliesAreRejectedWithoutInventingResults() throws Exception {
        ready();
        when(ollama.explainCourse(anyString(),anyString())).thenReturn("not JSON","{\"observation\":\"only\"}",ANSWER+" {}");
        ask(request()).andExpect(status().isBadGateway());
        ask(request()).andExpect(status().isBadGateway());
        ask(request()).andExpect(status().isBadGateway());
    }
}
