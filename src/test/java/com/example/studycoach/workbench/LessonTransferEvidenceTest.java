package com.example.studycoach.workbench;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class LessonTransferEvidenceTest {
 @Test void eachTransferCaseCanRetrieveItsRegisteredEvidence()throws Exception{
  var mapper=new ObjectMapper();
  var search=new GroundedLearningSearch(mapper);
  var rows=mapper.readTree(Path.of("frontend/src/lesson-transfer-cases.json").toFile());
  assertEquals(49,rows.size());
  for(var row:rows){
   String domain=row.path("domain").asText(),id=row.path("id").asText(),source=row.path("sourceId").asText();
   var result=search.search(domain,row.path("query").asText());
   assertEquals("MATCH",result.status(),domain+"/"+id);
   assertTrue(result.sources().stream().anyMatch(c->c.id().equals(source)),domain+"/"+id+" -> "+source);
  }
 }
}
