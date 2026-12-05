package com.example.studycoach.workbench;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.MediaType;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class MysqlCourseTest {
 @Autowired MockMvc mvc;
 @Autowired JdbcTemplate jdbc;
 @MockitoBean MysqlCourseEngine engine;
 static final String BASE="/api/workbench/mysql-course";
 static final String SQL="SELECT id,name FROM products WHERE stock>0 ORDER BY id";
 String request(boolean submit){return "{\"sql\":\""+SQL+"\",\"revision\":\"mysql84-v1\",\"submit\":"+submit+"}";}
 @Test void catalogDoesNotExposeAdditionalDataAndReadIsNotEvaluation()throws Exception{
  mvc.perform(get(BASE)).andExpect(status().isOk()).andExpect(jsonPath("$.units.length()").value(10)).andExpect(jsonPath("$.units[0].unit.whyLearn").isString()).andExpect(jsonPath("$.units[0].a").doesNotExist());
  mvc.perform(put(BASE+"/select/read")).andExpect(status().isNoContent());
  assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM mysql_course_reading",Integer.class));
  assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM mysql_course_attempts",Integer.class));
  verify(engine,never()).run(anyString(),anyBoolean());
 }
 @Test void publicRunNotSavedAndFullSubmissionChecksBoth()throws Exception{
  when(engine.run(SQL,false)).thenReturn(List.of(List.of("1","Pen"),List.of("3","Book")));
  when(engine.run(SQL,true)).thenReturn(List.of(List.of("2","Bag"),List.of("4","Ink")));
  mvc.perform(post(BASE+"/select/run").contentType(MediaType.APPLICATION_JSON).content(request(false))).andExpect(status().isOk()).andExpect(jsonPath("$.saved").value(false));
  assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM mysql_course_attempts",Integer.class));
  String response=mvc.perform(post(BASE+"/select/run").contentType(MediaType.APPLICATION_JSON).content(request(true))).andExpect(status().isOk()).andExpect(jsonPath("$.passed").value(2)).andExpect(jsonPath("$.saved").value(true)).andReturn().getResponse().getContentAsString();
  assertFalse(response.contains("Ink"));
  mvc.perform(get(BASE)).andExpect(jsonPath("$.units[0].latest.passed").value(2));
  assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM mysql_course_attempts",Integer.class));
 }
 @Test void incorrectAdditionalFixtureAndStaleRevision()throws Exception{
  when(engine.run(SQL,false)).thenReturn(List.of(List.of("1","Pen"),List.of("3","Book")));
  when(engine.run(SQL,true)).thenReturn(List.of(List.of("1","Pen")));
  mvc.perform(post(BASE+"/select/run").contentType(MediaType.APPLICATION_JSON).content(request(true))).andExpect(status().isOk()).andExpect(jsonPath("$.passed").value(1));
  mvc.perform(post(BASE+"/select/run").contentType(MediaType.APPLICATION_JSON).content(request(true).replace("mysql84-v1","old"))).andExpect(status().isConflict());
  assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM mysql_course_attempts",Integer.class));
 }
}
