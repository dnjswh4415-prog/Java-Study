package com.example.studycoach.workbench;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest @ActiveProfiles("test") @Transactional
class PredictionContextTest {
    @Autowired RetentionService retention;
    @Autowired AdaptiveInterviewService interviews;
    @Autowired WorkbenchCatalog lessons;

    @Test void everyPredictionHasTheSameInputInBothModesWithoutAnswerOrTransferHints(){
        int count=0;
        for(var card:retention.cards()){
            if(!"RECALL".equals(card.kind()))continue;
            String example=lessons.predictionCode(card.nodeId(),card.prompt());
            if(example==null)continue;
            count++;
            var session=retention.start("JAVA",2,"NEW",card.nodeId());
            assertEquals(2,session.items().size());
            for(var item:session.items()){
                assertEquals("RECALL".equals(item.kind())?example:null,item.example());
                assertNull(item.reference());
                assertNull(item.rubric());
            }
            var interview=interviews.start("JAVA",card.nodeId());
            assertEquals(example,interview.example(),card.nodeId());
            assertNull(interview.reference());
            assertNull(interview.followupReference());
            assertTrue(interview.sources().isEmpty());
        }
        assertEquals(16,count);
        assertNull(lessons.predictionCode("deep-references","이전 질문"));
        assertNull(lessons.predictionCode("advanced-concurrency","volatile int count"));
    }
}
