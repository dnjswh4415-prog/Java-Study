package com.example.studycoach.grader;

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
import static org.mockito.ArgumentMatchers.eq;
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
class GradeControllerTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean DockerSandbox sandbox;

    private static final String JAVA = "{\"challengeId\":601,\"code\":\"public class Main {}\"}";
    private static final String SQL = "{\"challengeId\":602,\"code\":\"SELECT department, COUNT(*) FROM employees GROUP BY department\"}";

    @Test
    void disabledByDefaultAndCannotRunCodeInServer() throws Exception {
        mvc.perform(get("/api/grade/challenges"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(601))
                .andExpect(jsonPath("$[1].id").value(602));
        mvc.perform(get("/api/grade/status"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(false));
        mvc.perform(post("/api/grade/submissions").contentType(MediaType.APPLICATION_JSON).content(JAVA))
                .andExpect(status().isServiceUnavailable());
        verify(sandbox, never()).run(eq(DockerSandbox.Kind.JAVA), anyString(), anyString(), anyString());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM code_submissions", Integer.class));
    }

    @Test
    void passesJavaTestsPersistsResultAndDoesNotEchoSourceInHistory() throws Exception {
        when(sandbox.enabled()).thenReturn(true);
        when(sandbox.run(eq(DockerSandbox.Kind.JAVA), anyString(), anyString(), anyString()))
                .thenReturn(new DockerSandbox.RunResult(0, "3"),
                        new DockerSandbox.RunResult(0, "-4"),
                        new DockerSandbox.RunResult(0, "2000000000"));
        mvc.perform(post("/api/grade/submissions").contentType(MediaType.APPLICATION_JSON).content(JAVA))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.correct").value(true))
                .andExpect(jsonPath("$.passedTests").value(3));
        mvc.perform(get("/api/grade/submissions"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].language").value("JAVA"))
                .andExpect(jsonPath("$[0].code").doesNotExist());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM code_submissions", Integer.class));
    }

    @Test
    void firstWrongSqlResultIsNotClaimedAsCorrect() throws Exception {
        when(sandbox.enabled()).thenReturn(true);
        when(sandbox.run(eq(DockerSandbox.Kind.SQL), anyString(), anyString(), anyString()))
                .thenReturn(new DockerSandbox.RunResult(0, "Backend\t1\nData\t1\nFrontend\t1"));
        mvc.perform(post("/api/grade/submissions").contentType(MediaType.APPLICATION_JSON).content(SQL))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.correct").value(false))
                .andExpect(jsonPath("$.passedTests").value(0))
                .andExpect(jsonPath("$.feedback").value(org.hamcrest.Matchers.containsString("예상과 다릅니다")));
    }

    @Test
    void sandboxErrorAndInvalidInputFailClosed() throws Exception {
        when(sandbox.enabled()).thenReturn(true);
        when(sandbox.run(eq(DockerSandbox.Kind.SQL), anyString(), anyString(), anyString()))
                .thenReturn(new DockerSandbox.RunResult(1, "SQL 문법 오류"));
        mvc.perform(post("/api/grade/submissions").contentType(MediaType.APPLICATION_JSON).content(SQL))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.correct").value(false))
                .andExpect(jsonPath("$.feedback").value(org.hamcrest.Matchers.containsString("문법 오류")));
        mvc.perform(post("/api/grade/submissions").contentType(MediaType.APPLICATION_JSON)
                .content("{\"challengeId\":601,\"code\":\"   \"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/grade/submissions").contentType(MediaType.APPLICATION_JSON)
                .content("{\"challengeId\":999,\"code\":\"foo\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/grade/submissions?limit=100"))
                .andExpect(status().isBadRequest());
    }
}
