package com.example.studycoach.workbench;

import com.example.studycoach.ai.OllamaClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GroundedMysqlExperimentTest {
 @Test void disabledIsDefaultAndNeverStartsDockerOrCallsModel()throws Exception{
  var mapper=new ObjectMapper();
  var search=new GroundedLearningSearch(mapper);
  var model=mock(OllamaClient.class);
  var disabled=new GroundedMysqlExperiment(false);
  var controller=new GroundedLearningController(search,model,mapper,disabled);
  for(String id:GroundedMysqlExperiment.IDS){
   assertEquals("MYSQL",search.card(id).orElseThrow().domain());
   assertFalse(controller.experiments().getBody().contains(id));
   assertEquals(404,assertThrows(ResponseStatusException.class,()->controller.experiment(id)).getStatusCode().value());
   assertEquals(503,assertThrows(ResponseStatusException.class,()->disabled.run(id)).getStatusCode().value());
  }
  assertEquals(404,assertThrows(ResponseStatusException.class,()->disabled.run("SELECT 1")).getStatusCode().value());
  verifyNoInteractions(model);
 }
 @Test @EnabledIfEnvironmentVariable(named="MYSQL_PLAYGROUND_SMOKE",matches="true")
 void protocolKeepsErrorsBeforeCompletionMarkers() throws Exception {
  try (var db = SpringProjectMysql.start();
       var client = new GroundedMysqlExperiment.Session(db.evidenceClient())) {
   for (int i = 0; i < 128; i++) {
    var rows = client.query("SELECT unknown_evidence_column");
    assertEquals(1, rows.size(), "expected one error before marker at query " + i);
    assertTrue(rows.getFirst().startsWith("ERROR 1054 "), "wrong error at query " + i);
    assertEquals("1", client.one("SELECT 1"));
   }
  }
 }
 @Test @EnabledIfEnvironmentVariable(named="MYSQL_PLAYGROUND_SMOKE",matches="true")
 void allFixedExperimentsUseActualMysqlAndNoModel()throws Exception{
  var mapper=new ObjectMapper();
  var model=mock(OllamaClient.class);
  var search=new GroundedLearningSearch(mapper);
  var controller=new GroundedLearningController(search,model,mapper,new GroundedMysqlExperiment(true));
  assertEquals(7,GroundedMysqlExperiment.IDS.size());
  for(String id:new java.util.TreeSet<>(GroundedMysqlExperiment.IDS)){
   assertTrue(controller.experiments().getBody().contains(id),id);
   var observation=controller.experiment(id).getBody();
   assertNotNull(observation);
   assertEquals(id,observation.sourceId());
   assertEquals("PASS",observation.status(),id+" "+observation);
   assertEquals(observation.expected(),observation.actual(),id);
   assertTrue(observation.limits().startsWith("MySQL 8.4."),id);
  }
  verifyNoInteractions(model);
 }
}
