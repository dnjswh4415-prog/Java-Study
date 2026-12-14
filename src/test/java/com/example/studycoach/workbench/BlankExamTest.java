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
  assertEquals(10,c.catalog().tasks().size());
  var json=new ObjectMapper().writeValueAsString(c.catalog());assertFalse(json.contains("solution"));assertFalse(json.contains("cases"));
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->c.submit("stock",new BlankExamController.Submission("code")));verifyNoInteractions(jdbc);
  when(box.enabled()).thenReturn(true);
  when(box.run(any(),anyString(),anyString(),anyString())).thenReturn(new DockerSandbox.RunResult(0,"wrong"));
  var r=c.submit("stock",new BlankExamController.Submission("code"));assertEquals(0,r.passed());assertEquals(5,r.total());
 }
 @Test @EnabledIfEnvironmentVariable(named="GRADER_SMOKE",matches="true")
 void allReferenceProgramsInRealContainers()throws Exception{
  var box=new DockerSandbox(true);List<BlankExamController.Task> tasks;
  try(var in=new ClassPathResource("blank-exam/tasks.json").getInputStream()){tasks=new ObjectMapper().readValue(in,new TypeReference<>(){});}
  try(var in=new ClassPathResource("blank-exam/delayed-tasks.json").getInputStream()){
   List<BlankExamController.Delayed> delayed=new ObjectMapper().readValue(in,new TypeReference<>(){});
   assertEquals(12,delayed.size());
   var all=new ArrayList<>(tasks);delayed.forEach(d->all.add(d.task()));tasks=all;
  }
  for(var t:tasks)for(var x:t.cases()){var r=box.run(DockerSandbox.Kind.JAVA,t.solution(),"",x.get(0));assertEquals(0,r.exitCode(),()->t.id()+" case "+(t.cases().indexOf(x)+1)+": "+r.output());assertEquals(x.get(1).strip(),r.output().strip(),()->t.id()+" case "+(t.cases().indexOf(x)+1));}
 }
}
