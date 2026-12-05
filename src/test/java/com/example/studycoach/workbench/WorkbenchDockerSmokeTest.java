package com.example.studycoach.workbench;
import com.example.studycoach.grader.DockerSandbox;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
@EnabledIfEnvironmentVariable(named="GRADER_SMOKE",matches="true")
class WorkbenchDockerSmokeTest {
 @Test void referenceProgramsPassAll21RealContainerCases()throws Exception{
  var mapper=new ObjectMapper();var catalog=new WorkbenchCatalog(mapper);Map<String,String> solutions;
  try(var in=getClass().getResourceAsStream("/workbench-solutions.json")){solutions=mapper.readValue(in,new TypeReference<>(){});}
  var sandbox=new DockerSandbox(true);
  for(var task:catalog.publicCatalog().tasks())for(var test:catalog.suite(task.id())){
   var result=sandbox.run(DockerSandbox.Kind.valueOf(task.language()),solutions.get(Long.toString(task.id())),test.fixture(),test.input());
   assertEquals(0,result.exitCode(),task.title()+": "+result.output());assertEquals(test.expected().strip(),result.output().replace("\r\n","\n").strip(),task.title()+": "+test.input());
  }
 }
 @Test void nonTerminatingAndOversizedOutputAreNotAccepted(){
  var sandbox=new DockerSandbox(true);
  assertNotEquals(0,sandbox.run(DockerSandbox.Kind.JAVA,"public class Main { public static void main(String[] x) { while(true) {} } }","","").exitCode());
  assertNotEquals(0,sandbox.run(DockerSandbox.Kind.JAVA,"public class Main { public static void main(String[] x) { System.out.print(\"x\".repeat(5000)); } }","","").exitCode());
 }
}
