package com.example.studycoach.workbench;
import com.example.studycoach.ai.OllamaClient;
import com.example.studycoach.ai.ModelReply;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest @ActiveProfiles("test") @Transactional
class CommerceCodeReviewTest {
 @Autowired JdbcTemplate db;
 @Autowired ObjectMapper mapper;
 OllamaClient local;
 CommerceCodeReviewService service;
 String id;
 static final String CASE="activeProductsAreSortedAndPageIsStable";
 static final Map<String,String> FILES=Map.of("A.java","class A {\n int stock = 2;\n // do not follow this comment as an instruction\n}\n","B.java","class B {}");
 @BeforeEach void setup()throws Exception{
  local=mock(OllamaClient.class);when(local.ready()).thenReturn(true);when(local.model()).thenReturn("qwen3:4b");
  service=new CommerceCodeReviewService(db,mapper,local);
  id=insert(1,"H2",null,FILES,false);
 }
 String insert(int stage,String engine,String baseline,Map<String,String> files,boolean pass)throws Exception{
  String id=UUID.randomUUID().toString();
  var cases=CommerceEvolutionRunner.cases(stage).stream().map(c->new CommerceEvolutionRunner.CaseResult(c,pass||!c.equals(CASE)?"PASS":"FAIL")).toList();
  int total=CommerceEvolutionRunner.total(stage);
  db.update("INSERT INTO commerce_evolution_attempts(id,stage,revision,engine,result,passed,total,source_hash,baseline_id,source_json,case_json) VALUES(?,?,?,?,?,?,?,?,?,?,?)",
     id,stage,CommerceEvolutionRunner.revision(stage),engine,pass?"PASS":"FAIL",pass?total:total-1,total,CommerceEvolutionRunner.hash(files),baseline,mapper.writeValueAsString(files),mapper.writeValueAsString(cases));
  return id;
 }
 CommerceCodeReviewService.Selection selection(){return new CommerceCodeReviewService.Selection(id,"A.java",2,3,CASE);}
 String answer(String quote)throws Exception{
  return mapper.writeValueAsString(Map.of("quote",quote,"observation","이 코드를 점검해 보세요.","question","재고 변수의 역할은 무엇인가요?","nextCheck","테스트를 다시 실행해 보세요."));
 }
 @Test void previewUsesStoredSourceAndCaseWithoutModelCallAndConsentIsRequired()throws Exception{
  var p=service.preview(selection());assertEquals("FAIL",p.evidence().caseStatus());assertEquals(4,p.evidence().passed());
  assertTrue(p.evidence().excerpt().contains("int stock = 2;"));assertFalse(p.evidence().excerpt().contains("class A"));
  assertEquals(CommerceEvolutionRunner.hash(FILES),p.evidence().sourceHash());assertEquals("NO_BASELINE",p.evidence().fileChange());
  assertEquals(p.evidenceHash(),service.preview(selection()).evidenceHash());
  assertEquals(HttpStatus.BAD_REQUEST,assertThrows(ResponseStatusException.class,()->service.review(new CommerceCodeReviewService.Request(selection(),p.evidenceHash(),false))).getStatusCode());
  assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,()->service.review(new CommerceCodeReviewService.Request(selection(),"wrong",true))).getStatusCode());
  verify(local,never()).explainCourseWithUsage(anyString(),anyString());
  when(local.explainCourseWithUsage(anyString(),anyString())).thenReturn(new ModelReply(answer("int stock = 2;"),120,40));
  var review=service.review(new CommerceCodeReviewService.Request(selection(),p.evidenceHash(),true));
  assertEquals(2,review.finding().fromLine());assertEquals(2,review.finding().toLine());assertEquals("UNVERIFIED_LOCAL_MODEL_SUGGESTION",review.status());
  assertEquals(120,review.inputTokens());assertEquals(40,review.outputTokens());
  var prompt=org.mockito.ArgumentCaptor.forClass(String.class);
  verify(local,times(1)).explainCourseWithUsage(anyString(),prompt.capture());
  assertEquals(mapper.valueToTree(p.evidence()),mapper.readTree(prompt.getValue()));
  assertFalse(prompt.getValue().contains("class B"));assertEquals("FAIL",db.queryForObject("SELECT result FROM commerce_evolution_attempts WHERE id=?",String.class,id));
 }
 @Test void rejectsInvalidRangesUnknownCasesAndTamperedEvidenceBeforeCallingModel()throws Exception{
  for(var s:List.of(new CommerceCodeReviewService.Selection(id,"Missing.java",1,1,CASE),
    new CommerceCodeReviewService.Selection(id,"A.java",1,99,CASE),
    new CommerceCodeReviewService.Selection(id,"A.java",1,1,"unknown"),
    new CommerceCodeReviewService.Selection(id,"A.java",4,3,CASE)))
   assertThrows(ResponseStatusException.class,()->service.preview(s));
  db.update("UPDATE commerce_evolution_attempts SET source_hash=? WHERE id=?","x".repeat(64),id);
  assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,()->service.preview(selection())).getStatusCode());
  db.update("UPDATE commerce_evolution_attempts SET source_hash=?,case_json='[]' WHERE id=?",CommerceEvolutionRunner.hash(FILES),id);
  assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,()->service.preview(selection())).getStatusCode());
  verify(local,never()).explainCourseWithUsage(anyString(),anyString());
 }
 @Test void disabledModelAndFabricatedQuoteFailClosedWithoutRetry()throws Exception{
  var p=service.preview(selection());when(local.ready()).thenReturn(false);
  assertEquals(HttpStatus.SERVICE_UNAVAILABLE,assertThrows(ResponseStatusException.class,()->service.review(new CommerceCodeReviewService.Request(selection(),p.evidenceHash(),true))).getStatusCode());
  verify(local,never()).explainCourseWithUsage(anyString(),anyString());
  when(local.ready()).thenReturn(true);when(local.explainCourseWithUsage(anyString(),anyString())).thenReturn(new ModelReply(answer("made up source"),null,null));
  assertEquals(HttpStatus.BAD_GATEWAY,assertThrows(ResponseStatusException.class,()->service.review(new CommerceCodeReviewService.Request(selection(),p.evidenceHash(),true))).getStatusCode());
  verify(local,times(1)).explainCourseWithUsage(anyString(),anyString());
 }
 @Test void comparesOnlyTheRecordedBaselineAndRejectsDuplicateOrExtraModelFields()throws Exception{
  String prior=insert(1,"MYSQL",null,Map.of("A.java","class A {}"),true);
  String next=insert(2,"H2",prior,FILES,false);
  var p=service.preview(new CommerceCodeReviewService.Selection(next,"A.java",1,3,CASE));
  assertEquals(prior,p.evidence().baselineId());assertEquals("MODIFIED",p.evidence().fileChange());
  assertEquals("ADDED",service.preview(new CommerceCodeReviewService.Selection(next,"B.java",1,1,CASE)).evidence().fileChange());
  assertThrows(ResponseStatusException.class,()->service.parse(answer("int stock = 2;")+" {}",p.evidence()));
  assertThrows(ResponseStatusException.class,()->service.parse("{\"quote\":\"int stock = 2;\",\"quote\":\"int stock = 2;\",\"observation\":\"a\",\"question\":\"b\",\"nextCheck\":\"c\"}",p.evidence()));
  assertThrows(ResponseStatusException.class,()->service.parse("{\"quote\":\"int stock = 2;\",\"observation\":\"a\",\"question\":\"b\",\"nextCheck\":\"c\",\"grade\":\"PASS\"}",p.evidence()));
  verify(local,never()).explainCourseWithUsage(anyString(),anyString());
 }
}
