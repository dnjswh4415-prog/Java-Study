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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class StudyControllerTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    @Test
    void topicsAndQuestionDoNotLeakTheAnswer() throws Exception {
        mvc.perform(get("/api/topics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
        mvc.perform(get("/api/topics/1/next"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.prompt").exists())
                .andExpect(jsonPath("$.options.length()").value(4))
                .andExpect(jsonPath("$.correctChoice").doesNotExist());
    }

    @Test
    void reasonAndReviewScheduleArePersisted() throws Exception {
        mvc.perform(post("/api/attempts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionId\":101,\"choice\":1,\"reason\":\"매개변수가 메서드 시그니처를 구분하기 때문입니다\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.correct").value(true))
                .andExpect(jsonPath("$.correctChoice").value(1))
                .andExpect(jsonPath("$.reviewIntervalDays").value(2))
                .andExpect(jsonPath("$.explanation").exists());
        Integer reasonCount = jdbc.queryForObject("SELECT COUNT(*) FROM attempts WHERE question_id=101 AND learner_reason IS NOT NULL", Integer.class);
        org.junit.jupiter.api.Assertions.assertEquals(1, reasonCount);
        mvc.perform(get("/api/progress"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.correct").value(1))
                .andExpect(jsonPath("$.due").value(0))
                .andExpect(jsonPath("$.byTopic.length()").value(3));
    }

    @Test
    void dueReviewIsPrioritizedAndAnswerIsHidden() throws Exception {
        mvc.perform(post("/api/attempts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionId\":102,\"choice\":1,\"reason\":\"생각이 틀릴 수도 있지만 먼저 풀이합니다\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.correct").value(false))
                .andExpect(jsonPath("$.reviewIntervalDays").value(1));
        jdbc.update("UPDATE review_schedules SET next_review_at = DATEADD('DAY', -1, CURRENT_TIMESTAMP) WHERE question_id = 102");
        mvc.perform(get("/api/reviews/due"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].question.id").value(102))
                .andExpect(jsonPath("$[0].question.correctChoice").doesNotExist());
        mvc.perform(get("/api/topics/1/next"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(102));
    }

    @Test
    void oldV1PayloadStillWorksAndInvalidAnswersAreRejected() throws Exception {
        mvc.perform(post("/api/attempts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionId\":301,\"choice\":2}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/attempts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionId\":101,\"choice\":5}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/attempts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionId\":9999,\"choice\":1}"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/topics/9999/next"))
                .andExpect(status().isNotFound());
    }
}
