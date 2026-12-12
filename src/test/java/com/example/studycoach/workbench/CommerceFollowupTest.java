package com.example.studycoach.workbench;
import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class CommerceFollowupTest {
 @Test void noEarlyCreditOrBestOfRepeatedAttemptsAndNoOverlap(){
  var anchor=LocalDateTime.of(2026,12,1,12,0);
  var rows=List.of(
   new CommerceFollowupController.Recall("a","s-transaction","RECALL","GOOD",anchor.plusHours(23)),
   new CommerceFollowupController.Recall("a","s-transaction","RECALL","AGAIN",anchor.plusDays(1)),
   new CommerceFollowupController.Recall("a","s-transaction","RECALL","GOOD",anchor.plusDays(1).plusHours(1)),
   new CommerceFollowupController.Recall("a","s-transaction","RECALL","GOOD",anchor.plusDays(3)),
   new CommerceFollowupController.Recall("b","s-transaction","TRANSFER","GOOD",anchor.plusDays(7)));
  var w=CommerceFollowupController.windows(anchor,anchor.plusDays(4),rows);
  assertEquals(5,w.size());assertEquals("OBSERVED",w.get(0).status());assertEquals(1,w.get(0).firstSelfRatings().size());
  assertEquals("AGAIN",w.get(0).firstSelfRatings().getFirst().rating());
  assertEquals("GOOD",w.get(1).firstSelfRatings().getFirst().rating());
  assertEquals("NOT_DUE",w.get(2).status());assertTrue(w.get(2).firstSelfRatings().isEmpty());
 }
 @Test void missedWindowsRemainMissingAndDoNotBecomeZeroScores(){
  var anchor=LocalDateTime.of(2026,12,1,12,0);
  var w=CommerceFollowupController.windows(anchor,anchor.plusDays(7),List.of());
  assertEquals("MISSED",w.get(0).status());assertEquals("MISSED",w.get(1).status());assertEquals("DUE",w.get(2).status());assertEquals("NOT_DUE",w.get(3).status());
 }
}
