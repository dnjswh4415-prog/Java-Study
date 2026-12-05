package com.example.studycoach.workbench;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.*;
class HybridEvidenceTest {
 @Test void scopeGuardPrecedesEmbeddingAndSemanticOnlyIsCandidate()throws Exception{
  var s=new GroundedLearningSearch(new ObjectMapper());var e=mock(LocalEmbeddingClient.class);var h=new HybridEvidenceService(s,e);
  assertEquals("OUT_OF_SCOPE",h.search("MYSQL","PostgreSQL 인덱스").status());verifyNoInteractions(e);
  when(e.vectors(anyList())).thenAnswer(inv->{
   List<String> input=inv.getArgument(0);var out=new ArrayList<double[]>();out.add(new double[]{1,0});
   for(int i=1;i<input.size();i++)out.add(input.get(i).contains("Virtual Thread")?new double[]{1,0}:new double[]{0,1});return out;
  });
  var r=h.search("JAVA","잠든 작업을 많이 처리하려면?");
  assertEquals("CANDIDATES",r.status());assertEquals("J21-VTHREAD",r.matches().getFirst().card().id());assertFalse(r.matches().getFirst().keyword());verify(e).vectors(anyList());
 }
 @Test void unavailableFallsBackWithoutFabricatingScore()throws Exception{
  var e=mock(LocalEmbeddingClient.class);
  when(e.vectors(anyList())).thenThrow(new ResponseStatusException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE));
  var h=new HybridEvidenceService(new GroundedLearningSearch(new ObjectMapper()),e);
  var r=h.search("MYSQL","EXPLAIN possible_keys");
  assertEquals("LEXICAL_FALLBACK",r.method());assertEquals("M84-EXPLAIN",r.matches().getFirst().card().id());assertNull(r.matches().getFirst().similarity());
 }
 @Test void validatesModelVectorsWithoutPretendingToRunModel()throws Exception{
  var m=new ObjectMapper();
  var v=LocalEmbeddingClient.parseVectors(m.readTree("{\"embeddings\":[[3,4],[1,0]]}"),2);
  assertArrayEquals(new double[]{.6,.8},v.getFirst(),1e-9);
  for(String raw:List.of("{\"embeddings\":[[0,0],[1,0]]}","{\"embeddings\":[[1,2],[1,2,3]]}","{\"embeddings\":[[1,2]]}","{\"embeddings\":[[\"1\",2],[1,0]]}")){
   assertThrows(ResponseStatusException.class,()->LocalEmbeddingClient.parseVectors(m.readTree(raw),2));
  }
 }
 @Test void cosineChecksDimensions(){assertEquals(1,HybridEvidenceService.cosine(new double[]{2,0},new double[]{1,0}),1e-9);assertEquals(0,HybridEvidenceService.cosine(new double[]{1,0},new double[]{0,1}),1e-9);assertThrows(IllegalArgumentException.class,()->HybridEvidenceService.cosine(new double[]{1},new double[]{1,0}));}
}
