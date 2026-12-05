package com.example.studycoach.workbench;
import com.example.studycoach.ai.OllamaClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class GroundedLearningTest {
 private final ObjectMapper mapper=new ObjectMapper();
 private GroundedLearningSearch search()throws Exception{return new GroundedLearningSearch(mapper);}
 @Test void domainAndVersionAndKoreanAliases()throws Exception{
  var s=search();
  assertEquals("S62-QUAL",s.search("SPRING","생성자로 주입할 빈을 Qualifier로 고르는 코드를 알려줘").sources().getFirst().id());
  assertEquals("J21-VTHREAD",s.search("JAVA","가상 스레드를 왜 사용해요?").sources().getFirst().id());
  assertEquals("M84-EXPLAIN",s.search("MYSQL","EXPLAIN possible_keys와 rows").sources().getFirst().id());
  assertEquals("OUT_OF_SCOPE",s.search("MYSQL","PostgreSQL 인덱스").status());
  assertEquals("OUT_OF_SCOPE",s.search("MYSQL","MySQL 8.0 인덱스").status());
  assertEquals("OUT_OF_SCOPE",s.search("JAVA","Java 17 stream").status());
  assertEquals("NO_MATCH",s.search("JAVA","playlist hashmapping").status());
  assertEquals("NO_MATCH",s.search("JAVA","오늘 밥 뭐 먹지").status());
 }
 @Test void unsupportedQuestionNeverCallsModel()throws Exception{
  var model=mock(OllamaClient.class);var c=new GroundedLearningController(search(),model,mapper);
  assertEquals(422,assertThrows(ResponseStatusException.class,()->c.explain(new GroundedLearningController.Request("MYSQL","H2 인덱스","grounded-v3",true))).getStatusCode().value());
  verifyNoInteractions(model);
 }
 @Test void evidenceMustBeActuallyRetrievedAndSupportMustBeExact()throws Exception{
  var s=search();var result=s.search("MYSQL","EXPLAIN possible_keys").sources();
  var c=new GroundedLearningController(s,mock(OllamaClient.class),mapper);
  String support=result.getFirst().evidence();
  String valid=mapper.writeValueAsString(java.util.Map.of("status","ANSWERED","claims",java.util.List.of(java.util.Map.of("text","추정 계획","sourceId","M84-EXPLAIN","support",support)),"whyLearn","이유","practice","실습","limits","한계"));
  assertEquals(1,c.parse(valid,result).claims().size());
  assertThrows(ResponseStatusException.class,()->c.parse(valid.replace("M84-EXPLAIN","FAKE"),result));
  assertThrows(ResponseStatusException.class,()->c.parse(valid.replace(support,"지어낸 근거 문자열입니다."),result));
  assertThrows(ResponseStatusException.class,()->c.parse(valid+" {}",result));
 }
}
