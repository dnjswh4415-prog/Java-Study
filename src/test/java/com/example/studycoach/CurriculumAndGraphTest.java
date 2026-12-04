package com.example.studycoach;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CurriculumAndGraphTest {
    @Autowired MockMvc mvc;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Test void practiceBankHasMetadataAndSeparateHoldout() throws Exception {
        mvc.perform(get("/api/curriculum")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(15))
                .andExpect(jsonPath("$[0].questionId").value(101))
                .andExpect(jsonPath("$[0].correctChoice").doesNotExist());
        assertEquals(12, jdbc.queryForObject("SELECT COUNT(*) FROM question_meta WHERE track='DIAGNOSTIC'", Integer.class));
        mvc.perform(get("/api/study-plan?limit=20")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAvailable").value(15));
    }

    @Test void bfsShortestPathAndInputGuard() throws Exception {
        mvc.perform(get("/api/concept-paths/102?maxDepth=3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendations[0].conceptId").value(105))
                .andExpect(jsonPath("$.recommendations[1].conceptId").value(201))
                .andExpect(jsonPath("$.recommendations[1].path[0]").value(102))
                .andExpect(jsonPath("$.recommendations[1].path[1]").value(201));
        mvc.perform(get("/api/concept-paths/301?maxDepth=2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendations[0].distance").value(1));
        mvc.perform(get("/api/concept-paths/9999")).andExpect(status().isNotFound());
        mvc.perform(get("/api/concept-paths/102?maxDepth=100"))
                .andExpect(status().isBadRequest());
    }
}
