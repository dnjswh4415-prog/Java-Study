package com.example.studycoach.workbench;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.MediaType;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class SpringCourseTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    static final String BASE="/api/workbench/spring-course";
    @Test void catalogContainsTenUnitsAndDoesNotExposeAnswerKey()throws Exception{
        mvc.perform(get(BASE)).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
         .andExpect(jsonPath("$.length()").value(10)).andExpect(jsonPath("$[0].whyLearn").isString())
         .andExpect(jsonPath("$[0].aiEra").isString()).andExpect(jsonPath("$[0].correct").doesNotExist())
         .andExpect(jsonPath("$[0].explanation").doesNotExist());
    }
    @Test void readingAndPredictionRemainIndependentAndLatestIsPersisted()throws Exception{
        mvc.perform(put(BASE+"/ioc/read")).andExpect(status().isNoContent());
        mvc.perform(put(BASE+"/ioc/read")).andExpect(status().isNoContent());
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM spring_course_reading WHERE unit_id='ioc'",Integer.class));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM spring_course_attempts",Integer.class));
        mvc.perform(post(BASE+"/ioc/answer").contentType(MediaType.APPLICATION_JSON).content("{\"choice\":0,\"revision\":\"spring-boot-3.5-v1\"}"))
         .andExpect(status().isOk()).andExpect(jsonPath("$.correct").value(false));
        mvc.perform(post(BASE+"/ioc/answer").contentType(MediaType.APPLICATION_JSON).content("{\"choice\":1,\"revision\":\"spring-boot-3.5-v1\"}"))
         .andExpect(status().isOk()).andExpect(jsonPath("$.correct").value(true)).andExpect(jsonPath("$.attempts").value(2));
        mvc.perform(get(BASE)).andExpect(jsonPath("$[0].read").value(true)).andExpect(jsonPath("$[0].latest.correct").value(true));
    }
    @Test void invalidAndStaleAnswersAreNotRecorded()throws Exception{
        mvc.perform(post(BASE+"/ioc/answer").contentType(MediaType.APPLICATION_JSON).content("{\"choice\":3,\"revision\":\"spring-boot-3.5-v1\"}")).andExpect(status().isBadRequest());
        mvc.perform(post(BASE+"/ioc/answer").contentType(MediaType.APPLICATION_JSON).content("{\"choice\":1,\"revision\":\"old\"}")).andExpect(status().isConflict());
        mvc.perform(put(BASE+"/missing/read")).andExpect(status().isNotFound());
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM spring_course_attempts",Integer.class));
    }
}
