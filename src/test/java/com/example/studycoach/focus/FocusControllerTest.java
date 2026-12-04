package com.example.studycoach.focus;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class FocusControllerTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    @Test
    void apiPersistsStateAndEnforcesOneSessionAndLegalTransitions() throws Exception {
        mvc.perform(get("/api/focus/current"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.session").value(org.hamcrest.Matchers.nullValue()));
        var created = mvc.perform(post("/api/focus/sessions").contentType(MediaType.APPLICATION_JSON)
                .content("{\"goal\":\"복습하기\",\"focusMinutes\":25,\"breakMinutes\":5}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.state").value("FOCUS"))
                .andReturn();
        long id = mapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(post("/api/focus/sessions").contentType(MediaType.APPLICATION_JSON)
                .content("{\"goal\":\"또 시작\",\"focusMinutes\":25,\"breakMinutes\":5}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/focus/sessions/" + id + "/pause"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.state").value("PAUSED"));
        mvc.perform(get("/api/focus/current"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.session.state").value("PAUSED"));
        mvc.perform(post("/api/focus/sessions/" + id + "/resume"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.state").value("FOCUS"));
        mvc.perform(post("/api/focus/sessions/" + id + "/stop"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.state").value("CANCELLED"));
        mvc.perform(get("/api/focus/history"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].state").value("CANCELLED"));
        mvc.perform(get("/api/focus/stats"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.completedToday").value(0));
    }

    @Test
    void rejectsInvalidRequests() throws Exception {
        mvc.perform(post("/api/focus/sessions").contentType(MediaType.APPLICATION_JSON)
                .content("{\"goal\":\" \",\"focusMinutes\":1,\"breakMinutes\":0}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/focus/history?limit=99")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/focus/sessions/999/pause")).andExpect(status().isNotFound());
    }
}
