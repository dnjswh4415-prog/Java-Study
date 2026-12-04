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
class MistakeControllerTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    private void answer(long questionId, int choice, String reason) throws Exception {
        mvc.perform(post("/api/attempts").contentType(MediaType.APPLICATION_JSON)
                .content("{\"questionId\":" + questionId + ",\"choice\":" + choice
                        + ",\"reason\":\"" + reason + "\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void wrongThenCorrectKeepsMistakeAndMarksItResolved() throws Exception {
        mvc.perform(get("/api/mistakes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMistakes").value(0))
                .andExpect(jsonPath("$.items.length()").value(0));
        answer(101, 2, "반환 타입만 다르면 된다고 생각했습니다");
        mvc.perform(get("/api/mistakes?status=UNRESOLVED&topicId=1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].questionId").value(101))
                .andExpect(jsonPath("$.items[0].selectedChoice").value(2))
                .andExpect(jsonPath("$.items[0].correctChoice").value(1))
                .andExpect(jsonPath("$.items[0].learnerReason").value("반환 타입만 다르면 된다고 생각했습니다"))
                .andExpect(jsonPath("$.items[0].resolved").value(false))
                .andExpect(jsonPath("$.unresolved").value(1));
        mvc.perform(put("/api/mistakes/101/note").contentType(MediaType.APPLICATION_JSON)
                .content("{\"cause\":\"CONCEPT\",\"note\":\"반환 타입은 오버로딩 기준이 아니다\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cause").value("CONCEPT"));
        answer(101, 1, "매개변수 목록이 서로 달라야 합니다");
        mvc.perform(get("/api/mistakes?status=RESOLVED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMistakes").value(1))
                .andExpect(jsonPath("$.unresolved").value(0))
                .andExpect(jsonPath("$.resolved").value(1))
                .andExpect(jsonPath("$.items[0].note").value("반환 타입은 오버로딩 기준이 아니다"))
                .andExpect(jsonPath("$.items[0].resolved").value(true));
        mvc.perform(get("/api/mistakes?status=UNRESOLVED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void paginationAndTopicFilterWorkAndLegacyReasonCanBeNull() throws Exception {
        jdbc.update("INSERT INTO attempts(question_id, selected_choice, is_correct) VALUES (101, 2, FALSE)");
        jdbc.update("INSERT INTO attempts(question_id, selected_choice, is_correct) VALUES (202, 1, FALSE)");
        mvc.perform(get("/api/mistakes?limit=1&offset=0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMistakes").value(2))
                .andExpect(jsonPath("$.filteredTotal").value(2))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.hasMore").value(true));
        mvc.perform(get("/api/mistakes?limit=1&offset=1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.hasMore").value(false));
        mvc.perform(get("/api/mistakes?topicId=2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMistakes").value(1))
                .andExpect(jsonPath("$.items[0].questionId").value(202))
                .andExpect(jsonPath("$.items[0].learnerReason").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void invalidFiltersAndNotesAreRejected() throws Exception {
        mvc.perform(get("/api/mistakes?limit=51")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/mistakes?offset=-1")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/mistakes?topicId=0")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/mistakes?status=WRONG")).andExpect(status().isBadRequest());
        mvc.perform(put("/api/mistakes/101/note").contentType(MediaType.APPLICATION_JSON)
                .content("{\"cause\":\"OTHER\",\"note\":\"읽기 부족\"}"))
                .andExpect(status().isNotFound());
        answer(101, 2, "매개변수와 반환 타입을 혼동했습니다");
        mvc.perform(put("/api/mistakes/101/note").contentType(MediaType.APPLICATION_JSON)
                .content("{\"cause\":\"CONCEPT\",\"note\":\"   \"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/mistakes/101/note").contentType(MediaType.APPLICATION_JSON)
                .content("{\"cause\":\"UNKNOWN\",\"note\":\"메모\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void futureReviewDoesNotAppearAsNextQuestionPrematurely() throws Exception {
        answer(101, 1, "매개변수 목록으로 구별합니다");
        answer(102, 2, "인터페이스에 의존하면 교체하기 쉽습니다");
        answer(103, 3, "불변 리스트라서 예외가 발생합니다");
        // Two new practice questions remain available; scheduled old ones stay hidden.
        mvc.perform(get("/api/topics/1/next"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(104));
    }
}
