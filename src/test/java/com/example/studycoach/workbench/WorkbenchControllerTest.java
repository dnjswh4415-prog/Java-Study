package com.example.studycoach.workbench;
import com.example.studycoach.grader.DockerSandbox;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.time.LocalDate;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class WorkbenchControllerTest {
 @Autowired MockMvc mvc; @Autowired JdbcTemplate jdbc; @Autowired ObjectMapper mapper; @Autowired WorkbenchCatalog catalog;
 @MockitoBean DockerSandbox sandbox;
 String json(Object body)throws Exception{return mapper.writeValueAsString(body);}
 String code()throws Exception{return json(Map.of("code","public class Main {}"));}
 @Test void nestedWorkbenchEntryForwardsToBuiltIndex()throws Exception{
  mvc.perform(get("/")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/learn/"));
  mvc.perform(get("/learn")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/learn/"));
  mvc.perform(get("/learn/")).andExpect(status().isOk()).andExpect(forwardedUrl("/learn/index.html"));
 }
 @Test void catalogIsReadableWithoutDockerAndDoesNotLeakPrivateTests()throws Exception{
  mvc.perform(get("/api/workbench/catalog")).andExpect(status().isOk()).andExpect(jsonPath("$.lessons.length()").value(28)).andExpect(jsonPath("$.tasks.length()").value(28)).andExpect(jsonPath("$.tests").doesNotExist()).andExpect(jsonPath("$.tasks[0].suite").doesNotExist());
  assertEquals(100,catalog.publicCatalog().tasks().stream().mapToInt(t->catalog.suite(t.id()).size()).sum());
  for(var l:catalog.publicCatalog().lessons()){assertTrue(l.sections().size()>=3);assertTrue(l.sourceUrl().startsWith("https://"));assertEquals(l.id(),catalog.task(l.taskId()).lessonId());}verifyNoInteractions(sandbox);
 }
 @Test void disabledGradingDoesNotWriteAndUnknownTaskIs404()throws Exception{
  mvc.perform(post("/api/workbench/tasks/1101/submit").contentType(MediaType.APPLICATION_JSON).content(code())).andExpect(status().isServiceUnavailable());
  mvc.perform(post("/api/workbench/tasks/999/run").contentType(MediaType.APPLICATION_JSON).content(code())).andExpect(status().isNotFound());
  assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM workbench_submissions",Integer.class));verify(sandbox,never()).run(any(),anyString(),anyString(),anyString());
 }
 @Test void draftsUseOptimisticRevisionAndPreserveExistingPractice()throws Exception{
  int old=jdbc.queryForObject("SELECT COUNT(*) FROM attempts",Integer.class);
  mvc.perform(put("/api/workbench/drafts/1101").contentType(MediaType.APPLICATION_JSON).content(json(Map.of("code","draft one","revision",0)))).andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(1));
  mvc.perform(put("/api/workbench/drafts/1101").contentType(MediaType.APPLICATION_JSON).content(json(Map.of("code","stale","revision",0)))).andExpect(status().isConflict());
  mvc.perform(put("/api/workbench/drafts/1101").contentType(MediaType.APPLICATION_JSON).content(json(Map.of("code","draft two","revision",1)))).andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(2));
  mvc.perform(get("/api/workbench/drafts/1101")).andExpect(jsonPath("$.code").value("draft two"));assertEquals(old,jdbc.queryForObject("SELECT COUNT(*) FROM attempts",Integer.class));
 }
 @Test void readingIsIdempotentAndSeparateFromCode()throws Exception{
  mvc.perform(put("/api/workbench/progress/string-value")).andExpect(status().isOk());mvc.perform(put("/api/workbench/progress/string-value")).andExpect(status().isOk());
  assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM workbench_progress WHERE lesson_id='string-value'",Integer.class));assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM workbench_submissions",Integer.class));mvc.perform(put("/api/workbench/progress/unknown")).andExpect(status().isNotFound());
 }
 void correct(){when(sandbox.enabled()).thenReturn(true);when(sandbox.run(any(),anyString(),anyString(),anyString())).thenAnswer(inv->{String input=inv.getArgument(3);return new DockerSandbox.RunResult(0,catalog.suite(1101).stream().filter(t->t.input().equals(input)).findFirst().orElseThrow().expected());});}
 @Test void onlySuccessfulJavaSampleProcessesExposeReplayAndMarkersStillAffectGrading() throws Exception {
  when(sandbox.enabled()).thenReturn(true);
  String log = "@step 2 n=1\n@step 3 n=2";
  when(sandbox.run(any(),anyString(),anyString(),anyString())).thenReturn(new DockerSandbox.RunResult(0,log));
  mvc.perform(post("/api/workbench/tasks/1101/run").contentType(MediaType.APPLICATION_JSON).content(code()))
     .andExpect(status().isOk()).andExpect(jsonPath("$.correct").value(false))
     .andExpect(jsonPath("$.sampleOutputs.length()").value(1)).andExpect(jsonPath("$.sampleOutputs[0]").value(log));
  for (String path : new String[]{"1101/submit","2101/run"}) {
   mvc.perform(post("/api/workbench/tasks/"+path).contentType(MediaType.APPLICATION_JSON).content(code()))
      .andExpect(status().isOk()).andExpect(jsonPath("$.sampleOutputs").isEmpty()).andExpect(jsonPath("$.sampleDifference").doesNotExist());
  }
  when(sandbox.run(any(),anyString(),anyString(),anyString())).thenReturn(new DockerSandbox.RunResult(1,"error"));
  mvc.perform(post("/api/workbench/tasks/1101/run").contentType(MediaType.APPLICATION_JSON).content(code()))
     .andExpect(status().isOk()).andExpect(jsonPath("$.sampleOutputs").isEmpty()).andExpect(jsonPath("$.sampleDifference").doesNotExist());
 }
 @Test void reportsTheFirstDifferenceOnlyAfterTheSameNormalizationAsTheJudge() throws Exception {
  when(sandbox.enabled()).thenReturn(true);
  when(sandbox.run(any(),anyString(),anyString(),anyString())).thenReturn(
      new DockerSandbox.RunResult(0,"  SAME\r\n"),new DockerSandbox.RunResult(0,"DIFF\tERENT"));
  mvc.perform(post("/api/workbench/tasks/1101/run").contentType(MediaType.APPLICATION_JSON).content(code()))
      .andExpect(status().isOk()).andExpect(jsonPath("$.passedTests").value(1))
      .andExpect(jsonPath("$.sampleDifference.sample").value(2))
      .andExpect(jsonPath("$.sampleDifference.line").value(1))
      .andExpect(jsonPath("$.sampleDifference.column").value(5))
      .andExpect(jsonPath("$.sampleDifference.expectedCodePoint").value(69))
      .andExpect(jsonPath("$.sampleDifference.actualCodePoint").value(9));
 }
 @Test void countsUnicodeCodePointsAndDistinguishesTheEndOfOutput(){
  var missing=WorkbenchController.firstDifference(1,"A\n😀Z","A\n😀");
  org.junit.jupiter.api.Assertions.assertEquals(new WorkbenchController.OutputDifference(1,2,2,90,null),missing);
  var extra=WorkbenchController.firstDifference(1,"","a");
  org.junit.jupiter.api.Assertions.assertEquals(new WorkbenchController.OutputDifference(1,1,1,null,97),extra);
  org.junit.jupiter.api.Assertions.assertNull(WorkbenchController.firstDifference(1,"ok","ok"));
 }
 @Test void sampleDiagnosticsAreRestrictedToFailedPublicJavaProcesses() throws Exception {
  when(sandbox.enabled()).thenReturn(true);
  String diagnostic="/tmp/Main.java:3: error: cannot find symbol";
  when(sandbox.run(any(),anyString(),anyString(),anyString())).thenReturn(new DockerSandbox.RunResult(1,diagnostic));
  mvc.perform(post("/api/workbench/tasks/1101/run").contentType(MediaType.APPLICATION_JSON).content(code()))
     .andExpect(status().isOk()).andExpect(jsonPath("$.sampleDiagnostic").value(diagnostic));
  for(String path:new String[]{"1101/submit","2101/run"}){
   mvc.perform(post("/api/workbench/tasks/"+path).contentType(MediaType.APPLICATION_JSON).content(code()))
      .andExpect(status().isOk()).andExpect(jsonPath("$.sampleDiagnostic").doesNotExist());
  }
  when(sandbox.run(any(),anyString(),anyString(),anyString())).thenReturn(new DockerSandbox.RunResult(-1,"timeout"));
  mvc.perform(post("/api/workbench/tasks/1101/run").contentType(MediaType.APPLICATION_JSON).content(code()))
     .andExpect(status().isOk()).andExpect(jsonPath("$.sampleDiagnostic").doesNotExist());
 }
 @Test void samplesDoNotPersistOrSchedule()throws Exception{
  correct();mvc.perform(post("/api/workbench/tasks/1101/run").contentType(MediaType.APPLICATION_JSON).content(code())).andExpect(status().isOk()).andExpect(jsonPath("$.totalTests").value(2)).andExpect(jsonPath("$.saved").value(false));assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM workbench_reviews",Integer.class));assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM workbench_submissions",Integer.class));
 }
 @Test void snapshotCodeAndReviewPersistWithoutPostponingEarlyReview()throws Exception{
  correct();String response=mvc.perform(post("/api/workbench/tasks/1101/submit").contentType(MediaType.APPLICATION_JSON).content(code())).andExpect(status().isOk()).andExpect(jsonPath("$.correct").value(true)).andExpect(jsonPath("$.totalTests").value(4)).andReturn().getResponse().getContentAsString();long id=mapper.readTree(response).get("id").asLong();
  mvc.perform(get("/api/workbench/history/"+id)).andExpect(jsonPath("$.code").value("public class Main {}")).andExpect(jsonPath("$.taskSnapshot").isString());
  jdbc.update("UPDATE workbench_reviews SET due_date=? WHERE task_id=1101",java.sql.Date.valueOf(LocalDate.now().plusDays(1)));
  mvc.perform(post("/api/workbench/tasks/1101/submit").contentType(MediaType.APPLICATION_JSON).content(code())).andExpect(status().isOk());
  assertEquals(LocalDate.now().plusDays(1),jdbc.queryForObject("SELECT due_date FROM workbench_reviews WHERE task_id=1101",java.sql.Date.class).toLocalDate());mvc.perform(get("/api/workbench/history")).andExpect(jsonPath("$[0].code").doesNotExist());
 }
 @Test void mismatchAndCompileErrorRemainLearnerResults()throws Exception{
  when(sandbox.enabled()).thenReturn(true);when(sandbox.run(any(),anyString(),anyString(),anyString())).thenReturn(new DockerSandbox.RunResult(0,"wrong"));
  mvc.perform(post("/api/workbench/tasks/1101/submit").contentType(MediaType.APPLICATION_JSON).content(code())).andExpect(jsonPath("$.correct").value(false)).andExpect(jsonPath("$.passedTests").value(0));
  when(sandbox.run(any(),anyString(),anyString(),anyString())).thenReturn(new DockerSandbox.RunResult(1,"compile error"));mvc.perform(post("/api/workbench/tasks/1101/run").contentType(MediaType.APPLICATION_JSON).content(code())).andExpect(jsonPath("$.feedback").value(org.hamcrest.Matchers.containsString("compile error")));
 }
 @Test void infrastructureFailureDoesNotBecomeWrongAnswerAndReleasesSlot()throws Exception{
  when(sandbox.enabled()).thenReturn(true);when(sandbox.run(any(),anyString(),anyString(),anyString())).thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));mvc.perform(post("/api/workbench/tasks/1101/submit").contentType(MediaType.APPLICATION_JSON).content(code())).andExpect(status().isServiceUnavailable());assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM workbench_submissions",Integer.class));reset(sandbox);correct();mvc.perform(post("/api/workbench/tasks/1101/run").contentType(MediaType.APPLICATION_JSON).content(code())).andExpect(status().isOk());
 }
 @Test void oversizedBlankAndNegativeRevisionAreRejected()throws Exception{
  mvc.perform(post("/api/workbench/tasks/1101/run").contentType(MediaType.APPLICATION_JSON).content(json(Map.of("code","가".repeat(1800))))).andExpect(status().isBadRequest());mvc.perform(post("/api/workbench/tasks/1101/run").contentType(MediaType.APPLICATION_JSON).content(json(Map.of("code"," ")))).andExpect(status().isBadRequest());mvc.perform(put("/api/workbench/drafts/1101").contentType(MediaType.APPLICATION_JSON).content(json(Map.of("code","a","revision",-1)))).andExpect(status().isBadRequest());
 }
}
