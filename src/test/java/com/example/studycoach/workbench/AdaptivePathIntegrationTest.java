package com.example.studycoach.workbench;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class AdaptivePathIntegrationTest {
 @Autowired AdaptivePathService service;
 @Autowired JdbcTemplate jdbc;
 @Autowired MockMvc mvc;
 @Test void freshRecordedFailureChangesPathEvidence()throws Exception{
  jdbc.update("INSERT INTO mysql_course_attempts(unit_id,revision,passed,total) VALUES('transaction','mysql84-v1',0,2)");
  var p=service.plan("s-transaction",3,true);
  var step=p.steps().stream().filter(x->x.id().equals("m-transaction")).findFirst().orElseThrow();
  assertEquals("REVISIT",step.status());assertTrue(step.modes().stream().anyMatch(m->m.mode().equals("MYSQL_EXECUTION")&&m.events()==1));
  mvc.perform(get("/api/workbench/adaptive-path/s-transaction").param("depth","3")).andExpect(status().isOk()).andExpect(jsonPath("$.target").value("s-transaction")).andExpect(header().string("Cache-Control","no-store"));
  mvc.perform(get("/api/workbench/adaptive-path/s-transaction").param("depth","9")).andExpect(status().isBadRequest());
 }
}
