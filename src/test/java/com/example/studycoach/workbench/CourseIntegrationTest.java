package com.example.studycoach.workbench;
import com.example.studycoach.ai.OllamaClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class CourseIntegrationTest {
 @Autowired MockMvc mvc;
 @Autowired JdbcTemplate jdbc;
 @Autowired UnifiedReviewService reviews;
 @Autowired LearningInsightsService insights;
 @MockitoBean OllamaClient ollama;
 @MockitoBean MysqlCourseEngine mysql;
 @Test void actualCourseRecordsKeepMethodsAndVersionsSeparate()throws Exception{
  var now=LocalDateTime.now();
  jdbc.update("INSERT INTO spring_course_attempts(unit_id,revision,choice,is_correct,created_at) VALUES('ioc','spring-boot-3.5-v1',0,FALSE,?)",Timestamp.valueOf(now.minusDays(3)));
  jdbc.update("INSERT INTO mysql_course_attempts(unit_id,revision,passed,total,created_at) VALUES('select','mysql84-v1',2,2,?)",Timestamp.valueOf(now.minusDays(1)));
  jdbc.update("INSERT INTO mysql_course_attempts(unit_id,revision,passed,total,created_at) VALUES('select','mysql84-v1',2,2,?)",Timestamp.valueOf(now));
  jdbc.update("INSERT INTO mysql_course_attempts(unit_id,revision,passed,total,created_at) VALUES('select','old',0,2,?)",Timestamp.valueOf(now));
  var entries=reviews.reviews();var spring=entries.stream().filter(e->e.type().equals("SPRING")).findFirst().orElseThrow();
  assertTrue(spring.due());var mysql=entries.stream().filter(e->e.type().equals("MYSQL")).findFirst().orElseThrow();
  assertEquals(2,mysql.attempts());assertEquals(now.toLocalDate().plusDays(1).toString(),mysql.dueAt().substring(0,10));
  assertEquals("#/mysql/select",mysql.href());
  var concepts=insights.dashboard().concepts();assertTrue(concepts.stream().anyMatch(c->c.key().equals("COURSE_spring_ioc")&&c.status().equals("REVISIT")));
  assertTrue(concepts.stream().anyMatch(c->c.key().equals("COURSE_mysql_select")&&c.modes().stream().anyMatch(m->m.mode().equals("MYSQL_EXECUTION")&&m.events()==2)));
  mvc.perform(get("/api/workbench/unified-reviews")).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"));
 }
 @Test void mysqlCoachIsOptInAndDoesNotPretendToExecute()throws Exception{
  String req="{\"unitId\":\"select\",\"revision\":\"mysql84-v1\",\"sql\":\"SELECT id FROM products\",\"mode\":\"hint\",\"consentToLocalAI\":false}";
  mvc.perform(post("/api/workbench/mysql-course/coach/review").contentType(MediaType.APPLICATION_JSON).content(req)).andExpect(status().isBadRequest());
  verify(ollama,never()).explainCourse(anyString(),anyString());
  when(ollama.ready()).thenReturn(true);when(ollama.model()).thenReturn("qwen3:4b");
  when(ollama.explainCourse(anyString(),anyString())).thenReturn("{\"observation\":\"정적\",\"reason\":\"조건\",\"whyLearn\":\"학습\",\"whyUse\":\"선택\",\"backend\":\"상품\",\"aiEra\":\"검증\",\"nextStep\":\"실행\",\"transferQuestion\":\"반례\",\"limits\":\"미실행\"}");
  mvc.perform(post("/api/workbench/mysql-course/coach/review").contentType(MediaType.APPLICATION_JSON).content(req.replace("false","true"))).andExpect(status().isOk()).andExpect(jsonPath("$.answer.limits").value("미실행"));
  verify(ollama).explainCourse(contains("MySQL 8.4"),contains("SQL 및 질문의 정적 검토만"));
  verify(mysql,never()).explain(anyString());
  var plan=new MysqlCourseEngine.Plan("course_a","8.4.6",java.util.List.of(java.util.Map.of("key","PRIMARY","rows","1")));
  when(mysql.explain("SELECT id FROM products")).thenReturn(plan);
  mvc.perform(post("/api/workbench/mysql-course/coach/review").contentType(MediaType.APPLICATION_JSON).content(req.replace("false","true").replace("}",",\"includeExplain\":true}"))).andExpect(status().isOk()).andExpect(jsonPath("$.plan.rows[0].key").value("PRIMARY"));
  verify(mysql).explain("SELECT id FROM products");
  verify(ollama).explainCourse(contains("실제 서버"),contains("PRIMARY"));
 }
}
