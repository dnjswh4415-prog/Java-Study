package com.example.studycoach;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class StudyPlanControllerTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    @Test
    void planRecommendsUnseenQuestionsAndHidesAnswers() throws Exception {
        mvc.perform(get("/api/study-plan?limit=3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(3))
                .andExpect(jsonPath("$.items[0].category").value("NEW"))
                .andExpect(jsonPath("$.items[0].correctChoice").doesNotExist())
                .andExpect(jsonPath("$.topicStats.length()").value(3));
        mvc.perform(get("/api/questions/101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(101))
                .andExpect(jsonPath("$.correctChoice").doesNotExist());
        mvc.perform(get("/api/study-plan?limit=0")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/questions/9999")).andExpect(status().isNotFound());
    }

    @Test
    void dueReviewComesBeforeNewQuestions() throws Exception {
        mvc.perform(post("/api/attempts").contentType(MediaType.APPLICATION_JSON)
                .content("{\"questionId\":102,\"choice\":1}"))
                .andExpect(status().isCreated());
        jdbc.update("UPDATE review_schedules SET next_review_at = DATEADD('DAY', -1, CURRENT_TIMESTAMP) WHERE question_id = 102");
        mvc.perform(get("/api/study-plan?limit=2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].questionId").value(102))
                .andExpect(jsonPath("$.items[0].category").value("REVIEW"));
    }

    @Test
    void dailyGoalCanBeChangedAndTodayCountReflectsAttempts() throws Exception {
        mvc.perform(get("/api/goals/daily"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.target").value(3))
                .andExpect(jsonPath("$.done").value(0));
        mvc.perform(put("/api/goals/daily").contentType(MediaType.APPLICATION_JSON)
                .content("{\"target\":4}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.target").value(4));
        mvc.perform(post("/api/attempts").contentType(MediaType.APPLICATION_JSON)
                .content("{\"questionId\":201,\"choice\":1}"))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/goals/daily"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.done").value(1))
                .andExpect(jsonPath("$.remaining").value(3));
        mvc.perform(put("/api/goals/daily").contentType(MediaType.APPLICATION_JSON)
                .content("{\"target\":0}"))
                .andExpect(status().isBadRequest());
    }
}
