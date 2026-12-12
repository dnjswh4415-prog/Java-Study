package com.example.studycoach.workbench;
import com.example.studycoach.grader.DockerSandbox;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest @ActiveProfiles("test") @Transactional
class DelayedExamTest {
 @Autowired JdbcTemplate db;
 @Autowired ObjectMapper mapper;
 @Test void hidesFutureFormsAndOnlySavesFirstDueAttempt()throws Exception{
  var sandbox=mock(DockerSandbox.class);when(sandbox.enabled()).thenReturn(true);
  var c=new BlankExamController(sandbox,db,mapper);
  assertEquals(10,c.catalog().tasks().size());
  assertEquals("BASELINE_REQUIRED",find(c,"reserve-release-7").state());
  insert("stock","obsolete",LocalDateTime.now().minusDays(40));
  assertEquals("BASELINE_REQUIRED",find(c,"reserve-release-7").state());
  insert("stock","blank-v1",LocalDateTime.now().minusDays(8));
  assertEquals("AVAILABLE",find(c,"reserve-release-7").state());
  var future=find(c,"reserve-two-30");assertEquals("WAITING",future.state());assertNull(future.question());
  assertThrows(ResponseStatusException.class,()->c.submitFollowup(future.id(),new BlankExamController.Submission("code")));
  verify(sandbox,never()).run(any(),anyString(),anyString(),anyString());
  when(sandbox.run(any(),anyString(),anyString(),anyString())).thenReturn(new DockerSandbox.RunResult(0,"wrong"));
  var result=c.submitFollowup("reserve-release-7",new BlankExamController.Submission("code","NO_AI_REPORTED",null));
  assertEquals(0,result.passed());var done=find(c,"reserve-release-7");
  assertEquals("SUBMITTED",done.state());assertNull(done.question());assertEquals(result.id(),done.firstAttempt().id());
  assertThrows(ResponseStatusException.class,()->c.submitFollowup(done.id(),new BlankExamController.Submission("code")));
  verify(sandbox,times(1)).run(any(),anyString(),anyString(),anyString());
  assertThrows(ResponseStatusException.class,()->c.submit(done.id(),new BlankExamController.Submission("code")));
 }
 private BlankExamController.Followup find(BlankExamController c,String id){return c.followups().stream().filter(r->r.id().equals(id)).findFirst().orElseThrow();}
 private void insert(String task,String rev,LocalDateTime time){db.update("INSERT INTO blank_exam_attempts(id,task_id,revision,source_code,passed,total,feedback,created_at) VALUES(?,?,?,'code',5,5,'test',?)",UUID.randomUUID().toString(),task,rev,time);}
}
