package com.example.studycoach;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ConceptControllerTest {
    @Autowired MockMvc mvc;

    @Test
    void seededCardsHaveReasonsExamplesMisconceptionsAndPracticeLinks() throws Exception {
        mvc.perform(get("/api/concepts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMatches").value(15))
                .andExpect(jsonPath("$.items.length()").value(15));
        mvc.perform(get("/api/concepts/101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topicTitle").value("Java"))
                .andExpect(jsonPath("$.practiceQuestionId").value(101))
                .andExpect(jsonPath("$.whyItMatters").isNotEmpty())
                .andExpect(jsonPath("$.practicalExample").isNotEmpty())
                .andExpect(jsonPath("$.misconception").isNotEmpty());
    }

    @Test
    void keywordIsLiteralAndTopicFilterAndLimitApply() throws Exception {
        mvc.perform(get("/api/concepts?query=인덱스"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMatches").value(1))
                .andExpect(jsonPath("$.items[0].id").value(302));
        mvc.perform(get("/api/concepts?query=%25"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMatches").value(0));
        mvc.perform(get("/api/concepts?topicId=2&limit=2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMatches").value(5))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].topicId").value(2));
        mvc.perform(get("/api/concepts?query=없을단어"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void invalidInputAndMissingCardAreHandled() throws Exception {
        mvc.perform(get("/api/concepts?limit=0")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/concepts?limit=31")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/concepts?topicId=0")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/concepts/9999")).andExpect(status().isNotFound());
    }
}
