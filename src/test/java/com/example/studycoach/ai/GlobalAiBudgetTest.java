package com.example.studycoach.ai;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest @ActiveProfiles("test") @org.springframework.test.context.TestPropertySource(properties={"coach.ai.global-cloud-limit=2"})
class GlobalAiBudgetTest{
 @Autowired GlobalAiBudget budget;@Autowired JdbcTemplate db;
 @Test void reservesFailedCallsAcrossProvidersAndCountsActualUsage(){
  db.update("DELETE FROM global_ai_calls");
  try{
   var a=budget.reserve("GPT","CLOUD");budget.finish(a,new ModelReply("x",11,7));var b=budget.reserve("CLAUDE","CLOUD");budget.finish(b,null);
   assertThrows(org.springframework.web.server.ResponseStatusException.class,()->budget.reserve("GPT","CLOUD"));
   var p=budget.status().stream().filter(x->x.pool().equals("CLOUD")).findFirst().orElseThrow();assertEquals(2,p.used());assertEquals(0,p.remaining());assertEquals(11,p.reportedInputTokens());assertEquals(1,p.inputMeasuredCalls());
   assertNotNull(budget.reserve("OLLAMA","LOCAL"));
  }finally{db.update("DELETE FROM global_ai_calls");}
 }
}
