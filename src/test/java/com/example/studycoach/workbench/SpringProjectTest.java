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
 @Test void historyScopesBeforeLimitingAndLabelsTrainingWithoutExposingSource()throws Exception{
  db.update("INSERT INTO spring_project_attempts(id,challenge_id,revision,source_json,result,passed,total,training_context,created_at) VALUES(?,?,?,?,?,?,?,?,?)",
    "earlier","seat-cancellation","seat-v1","{}","PASS",10,10,"PROGRESSIVE",java.sql.Timestamp.valueOf("2025-01-01 00:00:00"));
  for(int i=0;i<101;i++){
   db.update("INSERT INTO spring_project_attempts(id,challenge_id,revision,source_json,result,passed,total,created_at) VALUES(?,?,?,?,?,?,?,?)",
    "later-"+i,"reservation-api","spring-project-v1","{}","FAIL",1,10,java.sql.Timestamp.valueOf("2025-01-02 00:00:00"));
  }
  mvc.perform(get("/api/workbench/spring-project").param("challengeId","seat-cancellation"))
    .andExpect(status().isOk()).andExpect(jsonPath("$.history.length()").value(1))
    .andExpect(jsonPath("$.history[0].id").value("earlier"))
    .andExpect(jsonPath("$.history[0].trainingContext").value("PROGRESSIVE"));
  mvc.perform(get("/api/workbench/spring-project/history").param("challengeId","seat-cancellation"))
    .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
    .andExpect(jsonPath("$[0].trainingContext").value("PROGRESSIVE"))
    .andExpect(jsonPath("$[0].files").doesNotExist());
  mvc.perform(get("/api/workbench/spring-project/history"))
    .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(100))
    .andExpect(jsonPath("$[0].trainingContext").value("STANDALONE"));
  mvc.perform(get("/api/workbench/spring-project/history").param("challengeId","unknown"))
    .andExpect(status().isNotFound());
 }
 Map<String,String> files(){var m=new LinkedHashMap<String,String>();for(String f:SpringProjectRunner.FILES)m.put(f,"class Example {}");return m;}
 String request(String mode,String revision,Map<String,String> files)throws Exception{return mapper.writeValueAsString(Map.of("mode",mode,"revision",revision,"files",files));}
 @Test void publicRunsAndBuildErrorsDoNotCreateEvidenceButFullResultPersists()throws Exception{
  when(runner.run(eq("reservation-api"),eq(SpringProjectRunner.Engine.H2),eq(SpringProjectRunner.Mode.PUBLIC),anyMap())).thenReturn(new SpringProjectRunner.Run("PASS",4,4,"ok"));
  when(runner.run(eq("reservation-api"),eq(SpringProjectRunner.Engine.H2),eq(SpringProjectRunner.Mode.FULL),anyMap())).thenReturn(new SpringProjectRunner.Run("BUILD_ERROR",0,0,"compile"),new SpringProjectRunner.Run("FAIL",6,10,"retry"));
  mvc.perform(get("/api/workbench/spring-project")).andExpect(status().isOk()).andExpect(jsonPath("$.challenge.files.length()").value(3)).andExpect(jsonPath("$.challenge.fullTests").value(10)).andExpect(jsonPath("$.challenge.solution").doesNotExist());
  mvc.perform(post("/api/workbench/spring-project/run").contentType("application/json").content(request("PUBLIC","spring-project-v1",files()))).andExpect(status().isOk()).andExpect(jsonPath("$.saved").value(false));
  mvc.perform(post("/api/workbench/spring-project/run").contentType("application/json").content(request("FULL","spring-project-v1",files()))).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("BUILD_ERROR")).andExpect(jsonPath("$.saved").value(false));
  assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM spring_project_attempts",Integer.class));
  mvc.perform(post("/api/workbench/spring-project/run").contentType("application/json").content(request("FULL","spring-project-v1",files()))).andExpect(status().isOk()).andExpect(jsonPath("$.saved").value(true)).andExpect(jsonPath("$.passed").value(6));
  var h=controller.history().getFirst();assertEquals(files(),controller.detail(h.id()).files());assertEquals("spring-project-v1",h.revision());assertTrue(reviews.reviews().stream().anyMatch(e->e.type().equals("SPRING_PROJECT")&&e.href().equals("#/spring-project/reservation-api/H2")));
 }
 @Test void arbitraryPathsStaleRevisionAndOversizeRejectedBeforeRunner()throws Exception{
  var m=files();m.remove(SpringProjectRunner.FILES.getFirst());m.put("../../pom.xml","x");
  mvc.perform(post("/api/workbench/spring-project/run").contentType("application/json").content(request("PUBLIC","spring-project-v1",m))).andExpect(status().isBadRequest());
  mvc.perform(post("/api/workbench/spring-project/run").contentType("application/json").content(request("PUBLIC","old",files()))).andExpect(status().isConflict());
  m=files();m.put(SpringProjectRunner.FILES.getFirst(),"가".repeat(2700));
  mvc.perform(post("/api/workbench/spring-project/run").contentType("application/json").content(request("FULL","spring-project-v1",m))).andExpect(status().isBadRequest());
  verifyNoInteractions(runner);
 }
 @Test void variantsAndEngineAreIndependentAndExamDisablesPublicRun()throws Exception{
  mvc.perform(get("/api/workbench/spring-project").param("challengeId","coupon-claim")).andExpect(status().isOk()).andExpect(jsonPath("$.challenge.fullTests").value(8)).andExpect(jsonPath("$.options.length()").value(4));
  String exam=mapper.writeValueAsString(Map.of("mode","PUBLIC","revision","seat-v1","challengeId","seat-cancellation","engine","MYSQL","files",files()));
  mvc.perform(post("/api/workbench/spring-project/run").contentType("application/json").content(exam)).andExpect(status().isBadRequest());verify(runner,never()).run(anyString(),any(),any(),anyMap());
  when(runner.run(eq("coupon-claim"),eq(SpringProjectRunner.Engine.MYSQL),eq(SpringProjectRunner.Mode.FULL),anyMap())).thenReturn(new SpringProjectRunner.Run("PASS",8,8,"ok"));
  var req=mapper.writeValueAsString(Map.of("mode","FULL","revision","coupon-v1","challengeId","coupon-claim","engine","MYSQL","files",files()));
  mvc.perform(post("/api/workbench/spring-project/run").contentType("application/json").content(req)).andExpect(status().isOk()).andExpect(jsonPath("$.engine").value("MYSQL"));
  assertTrue(reviews.reviews().stream().anyMatch(e->e.id().equals("coupon-claim:MYSQL")&&e.href().endsWith("/MYSQL")));
 }
 @Test void bundleExamHasNoPublicModeOrHintsAndSavesItsOwnHistory() throws Exception {
  String id="bundle-reservation";
  mvc.perform(get("/api/workbench/spring-project").param("challengeId",id))
   .andExpect(status().isOk()).andExpect(jsonPath("$.challenge.hints").isEmpty())
   .andExpect(jsonPath("$.challenge.publicTests").value(0)).andExpect(jsonPath("$.challenge.fullTests").value(12));
  var req=new SpringProjectController.Submission("bundle-v1",SpringProjectRunner.Mode.PUBLIC,files(),id,SpringProjectRunner.Engine.H2);
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->controller.run(req));
  verify(runner,never()).run(anyString(),any(),any(),anyMap());
  var full=SpringProjectRunner.Mode.FULL;
  when(runner.run(eq(id),eq(SpringProjectRunner.Engine.H2),eq(full),anyMap()))
    .thenReturn(new SpringProjectRunner.Run("FAIL",8,12,"재검토"));
  var result=controller.run(new SpringProjectController.Submission("bundle-v1",full,files(),id,SpringProjectRunner.Engine.H2));
  assertTrue(result.saved());
  assertEquals(8,controller.history(id).getFirst().passed());
  assertTrue(controller.history("seat-cancellation").isEmpty());
  assertTrue(reviews.reviews().stream().anyMatch(x->x.href().equals("#/spring-project/bundle-reservation/H2")));
 }
 @Test void perCaseProtocolRejectsUnknownDuplicatesAndInconsistentCounts(){
  var checks=SpringProjectRunner.CHECKS.get("coupon-claim").subList(0,4);StringBuilder text=new StringBuilder("RESULT|FAIL|3|4\\n".replace("\\n","\n"));for(int i=0;i<4;i++)text.append("CASE|").append(checks.get(i).id()).append("|").append(i==0?"FAIL":"PASS").append("\n");
  var raw=text.toString();var ok=SpringProjectRunner.parse("coupon-claim",SpringProjectRunner.Mode.PUBLIC,raw);assertEquals(4,ok.cases().size());assertEquals("정상 발급",ok.cases().getFirst().label());
  for(String invalid:List.of(raw.replace(checks.getFirst().id(),"unknown"),raw.replace(checks.get(1).id(),checks.getFirst().id()),raw.replace("3|4","2|4")))assertThrows(org.springframework.web.server.ResponseStatusException.class,()->SpringProjectRunner.parse("coupon-claim",SpringProjectRunner.Mode.PUBLIC,invalid));
 }
 @Test void independentCompileFailureReportsOnlyAnAllowedLocationAndDoesNotSave()throws Exception{
  var mode=SpringProjectRunner.Mode.FULL;
  String header="RESULT|BUILD_ERROR|0|0\n";
  var build=SpringProjectRunner.parse("seat-cancellation",mode,header+"SOURCE|ReservationService.java|3|19\n");
  when(runner.run(eq("seat-cancellation"),eq(SpringProjectRunner.Engine.H2),eq(mode),anyMap())).thenReturn(build);
  var source=files();
  source.put("ReservationService.java","class ReservationService {\n\n    int missing = ;\n}");
  String req=mapper.writeValueAsString(Map.of("mode","FULL","revision","seat-v1","challengeId","seat-cancellation","files",source));
  mvc.perform(post("/api/workbench/spring-project/run").contentType("application/json").content(req))
    .andExpect(status().isOk()).andExpect(jsonPath("$.saved").value(false))
    .andExpect(jsonPath("$.location.file").value("ReservationService.java"))
    .andExpect(jsonPath("$.location.line").value(3)).andExpect(jsonPath("$.location.column").value(19));
  assertTrue(controller.history().isEmpty());
  for(String extra:List.of("","SOURCE|CancelFullTest.java|1|2","SOURCE|ReservationService.java|0|1",
          "SOURCE|ReservationService.java|1|2\nprivate","SOURCE|../ReservationService.java|1|2")){
   var result=SpringProjectRunner.parse("seat-cancellation",mode,header+extra);
   assertNull(result.location());
   assertFalse(result.feedback().contains("공개 실행"));
   assertFalse(result.feedback().contains("private"));
  }
 }
 @Test void protocolRejectsImpossibleOrIncompleteReports(){
  assertEquals(10,SpringProjectRunner.parse(SpringProjectRunner.Mode.FULL,"RESULT|PASS|10|10\n").passed());
  assertEquals("FAIL",SpringProjectRunner.parse(SpringProjectRunner.Mode.PUBLIC,"RESULT|FAIL|2|4").status());
  assertEquals("BUILD_ERROR",SpringProjectRunner.parse(SpringProjectRunner.Mode.PUBLIC,"RESULT|BUILD_ERROR|0|0\ncompiler").status());
  for(String raw:List.of("RESULT|PASS|9|10","RESULT|FAIL|10|10","RESULT|PASS|4|4","RESULT|PASS|-1|10","RESULT|EXECUTION_ERROR|1|2","garbage"))assertThrows(org.springframework.web.server.ResponseStatusException.class,()->SpringProjectRunner.parse(SpringProjectRunner.Mode.FULL,raw));
 }
}
