package com.example.studycoach.workbench;
import com.example.studycoach.grader.DockerSandbox;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.core.io.ClassPathResource;
import com.fasterxml.jackson.core.type.TypeReference;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class BlankExamTest{
 @Test void noAnswersInCatalogAndInfrastructureFailureDoesNotWrite()throws Exception{
  var box=mock(DockerSandbox.class);var jdbc=mock(JdbcTemplate.class);var c=new BlankExamController(box,jdbc,new ObjectMapper());
  assertEquals(11,c.catalog().tasks().size());
  var json=new ObjectMapper().writeValueAsString(c.catalog());assertFalse(json.contains("solution"));assertFalse(json.contains("cases"));
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->c.submit("stock",new BlankExamController.Submission("code")));verifyNoInteractions(jdbc);
  when(box.enabled()).thenReturn(true);
  when(box.run(any(),anyString(),anyString(),anyString())).thenReturn(new DockerSandbox.RunResult(0,"wrong"));
  var r=c.submit("stock",new BlankExamController.Submission("code"));assertEquals(0,r.passed());assertEquals(5,r.total());
 }
 @Test void rehearsalUsesOnlyLearnerDataAndDistinguishesErrorsFromOutput()throws Exception{
  var box=mock(DockerSandbox.class);
  var db=mock(JdbcTemplate.class);
  var c=new BlankExamController(box,db,new ObjectMapper());
  var probe=new BlankExamController.Probe("code","custom","A\nB");
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->c.practice("stock",probe));
  when(box.enabled()).thenReturn(true);
  for(String bad:List.of("한".repeat(1001),"a\0b"))
   assertThrows(org.springframework.web.server.ResponseStatusException.class,()->c.practice("stock",new BlankExamController.Probe("code",bad,"")));
  verify(box,never()).run(any(),any(),any(),any());
  when(box.run(DockerSandbox.Kind.JAVA,"code","","custom")).thenReturn(
   new DockerSandbox.RunResult(0,"A\r\nB\n"),new DockerSandbox.RunResult(0,"A"),
   new DockerSandbox.RunResult(0,"A\nB\nC"),new DockerSandbox.RunResult(1,"failure"));
  var same=c.practice("stock",probe);
  assertTrue(same.completed());assertNull(same.firstDifference());
  assertEquals(2,c.practice("stock",probe).firstDifference());
  assertEquals(3,c.practice("stock",probe).firstDifference());
  var failed=c.practice("stock",probe);
  assertFalse(failed.completed());assertNull(failed.firstDifference());assertEquals("failure",failed.output());
  verifyNoInteractions(db);
 }
 @Test @EnabledIfEnvironmentVariable(named="GRADER_SMOKE",matches="true")
 void allReferenceProgramsInRealContainers()throws Exception{
  var box=new DockerSandbox(true);List<BlankExamController.Task> tasks;
  try(var in=new ClassPathResource("blank-exam/tasks.json").getInputStream()){tasks=new ObjectMapper().readValue(in,new TypeReference<>(){});}
  var jdbc=mock(JdbcTemplate.class);
  var controller=new BlankExamController(box,jdbc,new ObjectMapper());
  String id="api-rate-limit";
  String correct=tasks.stream().filter(t->t.id().equals(id)).findFirst().orElseThrow().solution();
  String input="2 1 10\n0 A\n10 A\n",expected="ALLOW 0\nALLOW 0";
  var defect=controller.practice(id,new BlankExamController.Probe(correct.replace("<=t-window","<t-window"),input,expected));
  assertTrue(defect.completed(),defect.output());
  assertEquals(2,defect.firstDifference());
  var fixed=controller.practice(id,new BlankExamController.Probe(correct,input,expected));
  assertTrue(fixed.completed(),fixed.output());
  assertNull(fixed.firstDifference());
  verifyNoInteractions(jdbc);
  try(var in=new ClassPathResource("blank-exam/delayed-tasks.json").getInputStream()){
   List<BlankExamController.Delayed> delayed=new ObjectMapper().readValue(in,new TypeReference<>(){});
   assertEquals(14,delayed.size());
   var all=new ArrayList<>(tasks);delayed.forEach(d->all.add(d.task()));tasks=all;
  }
  for(var t:tasks)for(var x:t.cases()){var r=box.run(DockerSandbox.Kind.JAVA,t.solution(),"",x.get(0));assertEquals(0,r.exitCode(),()->t.id()+" case "+(t.cases().indexOf(x)+1)+": "+r.output());assertEquals(x.get(1).strip(),r.output().strip(),()->t.id()+" case "+(t.cases().indexOf(x)+1));}
 }
}
