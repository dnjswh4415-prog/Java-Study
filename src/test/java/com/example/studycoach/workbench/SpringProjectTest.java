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
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class SpringProjectTest{
 @Autowired MockMvc mvc;@Autowired ObjectMapper mapper;@Autowired JdbcTemplate db;@Autowired SpringProjectController controller;@Autowired UnifiedReviewService reviews;
 @MockitoBean SpringProjectRunner runner;
 Map<String,String> files(){var m=new LinkedHashMap<String,String>();for(String f:SpringProjectRunner.FILES)m.put(f,"class Example {}");return m;}
 String request(String mode,String revision,Map<String,String> files)throws Exception{return mapper.writeValueAsString(Map.of("mode",mode,"revision",revision,"files",files));}
 @Test void publicRunsAndBuildErrorsDoNotCreateEvidenceButFullResultPersists()throws Exception{
  when(runner.run(eq(SpringProjectRunner.Mode.PUBLIC),anyMap())).thenReturn(new SpringProjectRunner.Run("PASS",4,4,"ok"));
  when(runner.run(eq(SpringProjectRunner.Mode.FULL),anyMap())).thenReturn(new SpringProjectRunner.Run("BUILD_ERROR",0,0,"compile"),new SpringProjectRunner.Run("FAIL",6,10,"retry"));
  mvc.perform(get("/api/workbench/spring-project")).andExpect(status().isOk()).andExpect(jsonPath("$.challenge.files.length()").value(3)).andExpect(jsonPath("$.challenge.fullTests").value(10)).andExpect(jsonPath("$.challenge.solution").doesNotExist());
  mvc.perform(post("/api/workbench/spring-project/run").contentType("application/json").content(request("PUBLIC","spring-project-v1",files()))).andExpect(status().isOk()).andExpect(jsonPath("$.saved").value(false));
  mvc.perform(post("/api/workbench/spring-project/run").contentType("application/json").content(request("FULL","spring-project-v1",files()))).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("BUILD_ERROR")).andExpect(jsonPath("$.saved").value(false));
  assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM spring_project_attempts",Integer.class));
  mvc.perform(post("/api/workbench/spring-project/run").contentType("application/json").content(request("FULL","spring-project-v1",files()))).andExpect(status().isOk()).andExpect(jsonPath("$.saved").value(true)).andExpect(jsonPath("$.passed").value(6));
  var h=controller.history().getFirst();assertEquals(files(),controller.detail(h.id()).files());assertEquals("spring-project-v1",h.revision());assertTrue(reviews.reviews().stream().anyMatch(e->e.type().equals("SPRING_PROJECT")&&e.href().equals("#/spring-project")));
 }
 @Test void arbitraryPathsStaleRevisionAndOversizeRejectedBeforeRunner()throws Exception{
  var m=files();m.remove(SpringProjectRunner.FILES.getFirst());m.put("../../pom.xml","x");
  mvc.perform(post("/api/workbench/spring-project/run").contentType("application/json").content(request("PUBLIC","spring-project-v1",m))).andExpect(status().isBadRequest());
  mvc.perform(post("/api/workbench/spring-project/run").contentType("application/json").content(request("PUBLIC","old",files()))).andExpect(status().isConflict());
  m=files();m.put(SpringProjectRunner.FILES.getFirst(),"가".repeat(2700));
  mvc.perform(post("/api/workbench/spring-project/run").contentType("application/json").content(request("FULL","spring-project-v1",m))).andExpect(status().isBadRequest());
  verifyNoInteractions(runner);
 }
 @Test void protocolRejectsImpossibleOrIncompleteReports(){
  assertEquals(10,SpringProjectRunner.parse(SpringProjectRunner.Mode.FULL,"RESULT|PASS|10|10\n").passed());
  assertEquals("FAIL",SpringProjectRunner.parse(SpringProjectRunner.Mode.PUBLIC,"RESULT|FAIL|2|4").status());
  assertEquals("BUILD_ERROR",SpringProjectRunner.parse(SpringProjectRunner.Mode.PUBLIC,"RESULT|BUILD_ERROR|0|0\ncompiler").status());
  for(String raw:List.of("RESULT|PASS|9|10","RESULT|FAIL|10|10","RESULT|PASS|4|4","RESULT|PASS|-1|10","RESULT|EXECUTION_ERROR|1|2","garbage"))assertThrows(org.springframework.web.server.ResponseStatusException.class,()->SpringProjectRunner.parse(SpringProjectRunner.Mode.FULL,raw));
 }
}
