package com.example.studycoach.workbench;
import com.example.studycoach.grader.DockerSandbox;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CounterexampleExamTest {
 static final String WALLET="5 0 2\nx A 1\nx A 2\n";
 static final String WALLET_EXPECTED="OK\nCONFLICT\n4 1";
 static final String JOB="3\nCLAIM j a\nCOMPLETE j a\nCLAIM j b\n";
 static final String JOB_EXPECTED="OK\nOK\nCONFLICT\n0 1";
 @Test void rejectsInvalidInputAndDisabledSandboxWithoutRunning()throws Exception{
  var box=mock(DockerSandbox.class);var controller=new CounterexampleExamController(box,new ObjectMapper());
  assertEquals(2,controller.catalog().tasks().size());
  for(String input:new String[]{"5 0 2\nx A 1","-1 0 0","5 0 1\nx C 2","5 0 0 trailing","5 0 101","5 0 1\nx A 100001"})
   assertThrows(ResponseStatusException.class,()->controller.run("wallet-key",new CounterexampleExamController.Request(input,WALLET_EXPECTED)));
  assertThrows(ResponseStatusException.class,()->controller.run("wallet-key",new CounterexampleExamController.Request(WALLET,WALLET_EXPECTED)));
  verify(box,never()).run(any(),anyString(),anyString(),anyString());
 }
 @Test void predictionAndDifferenceAreBothRequiredAndFailureIsUnscored()throws Exception{
  var box=mock(DockerSandbox.class);when(box.enabled()).thenReturn(true);
  var c=new CounterexampleExamController(box,new ObjectMapper());
  var pass=new DockerSandbox.RunResult(0,WALLET_EXPECTED);var mutant=new DockerSandbox.RunResult(0,"OK\nREPLAY\n4 1");
  when(box.run(any(),anyString(),anyString(),eq(WALLET))).thenReturn(pass,mutant,pass,mutant,pass,pass,new DockerSandbox.RunResult(1,"error"),mutant);
  var result=c.run("wallet-key",new CounterexampleExamController.Request(WALLET,WALLET_EXPECTED));
  assertEquals("PASS",result.status());assertTrue(result.predictionCorrect());assertTrue(result.counterexampleFound());
  assertEquals("REVISIT",c.run("wallet-key",new CounterexampleExamController.Request(WALLET,"wrong")).status());
  var same=c.run("wallet-key",new CounterexampleExamController.Request(WALLET,WALLET_EXPECTED));assertFalse(same.counterexampleFound());
  var unscored=c.run("wallet-key",new CounterexampleExamController.Request(WALLET,WALLET_EXPECTED));assertEquals("UNSCORED",unscored.status());assertNull(unscored.predictionCorrect());
  verify(box,times(8)).run(any(),anyString(),anyString(),eq(WALLET));
 }
 @Test @EnabledIfEnvironmentVariable(named="GRADER_SMOKE",matches="true")
 void actualFixedProgramsExposeBothDefects()throws Exception{
  var c=new CounterexampleExamController(new DockerSandbox(true),new ObjectMapper());
  var wallet=c.run("wallet-key",new CounterexampleExamController.Request(WALLET,WALLET_EXPECTED));
  assertEquals("PASS",wallet.status(),wallet.toString());assertEquals(WALLET_EXPECTED,wallet.referenceOutput());
  assertEquals("OK\nREPLAY\n4 1",wallet.candidateOutput());
  var job=c.run("job-state",new CounterexampleExamController.Request(JOB,JOB_EXPECTED));
  assertEquals("PASS",job.status(),job.toString());assertEquals(JOB_EXPECTED,job.referenceOutput());
  assertEquals("OK\nOK\nOK\n1 1",job.candidateOutput());
 }
}
