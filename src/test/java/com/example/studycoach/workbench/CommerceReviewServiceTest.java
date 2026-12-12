package com.example.studycoach.workbench;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.time.LocalDateTime;
import static org.junit.jupiter.api.Assertions.*;
class CommerceReviewServiceTest{
 static final LocalDateTime NOW=LocalDateTime.of(2026,12,12,12,0);
 static CommerceReviewService.Observation o(String engine,String id,String status,String hash,int minutes){
  return new CommerceReviewService.Observation(engine,id,status,hash,NOW.minusMinutes(minutes));
 }
 @Test void repeatedDistinctFailuresStaySeparateAndPassClosesStreak(){
  var rows=List.of(o("H2","rollback","FAIL","a",0),o("H2","rollback","FAIL","a",1),o("H2","rollback","ERROR","x",2),
   o("H2","rollback","FAIL","b",3),o("H2","rollback","PASS","c",4),o("H2","rollback","FAIL","d",5),
   o("MYSQL","rollback","FAIL","a",0),o("MYSQL","rollback","PASS","b",1),o("MYSQL","rollback","FAIL","c",2),
   o("H2","owner","PASS","a",0),o("H2","owner","FAIL","b",1),o("H2","owner","FAIL","c",2));
  var out=CommerceReviewService.summarize(rows);
  assertEquals(1,out.size());assertEquals("H2",out.getFirst().engine());assertEquals("rollback",out.getFirst().caseId());assertEquals(2,out.getFirst().distinctFailedSources());
 }
 @Test void repeatedSameCodeAndExecutionErrorsAloneAreNotRecommendations(){
  assertTrue(CommerceReviewService.summarize(List.of(o("H2","x","FAIL","a",0),o("H2","x","FAIL","a",1),o("H2","x","ERROR","b",2))).isEmpty());
 }
}
