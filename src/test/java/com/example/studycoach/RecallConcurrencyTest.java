package com.example.studycoach;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:recall-concurrency;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000")
@ActiveProfiles("test")
class RecallConcurrencyTest {
    @Autowired RecallService service;
    @Autowired JdbcTemplate jdbc;

    @Test void parallelTabsResumeOneSessionAndCannotSubmitOrAssessTwice() throws Exception {
        ExecutorService pool=Executors.newFixedThreadPool(2);
        try {
            var startGate=new CyclicBarrier(2);
            Callable<Long> start=()->{startGate.await(5,TimeUnit.SECONDS);return service.start(1001).id();};
            var starts=pool.invokeAll(List.of(start,start),15,TimeUnit.SECONDS);
            long id=starts.get(0).get();
            assertEquals(id,starts.get(1).get());
            assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM recall_sessions WHERE question_id=1001",Integer.class));
            var answerGate=new CyclicBarrier(2);
            Callable<Integer> answer=()->{
                answerGate.await(5,TimeUnit.SECONDS);
                try{service.submit(id,"parallel answer");return 200;}
                catch(ResponseStatusException e){return e.getStatusCode().value();}
            };
            var answers=pool.invokeAll(List.of(answer,answer),15,TimeUnit.SECONDS);
            assertEquals(List.of(200,409),answers.stream().map(f->{try{return f.get();}catch(Exception e){throw new RuntimeException(e);}}).sorted().toList());
            var rateGate=new CyclicBarrier(2);
            Callable<Integer> rate=()->{
                rateGate.await(5,TimeUnit.SECONDS);
                try{service.assess(id,RecallService.Rating.GOOD);return 200;}
                catch(ResponseStatusException e){return e.getStatusCode().value();}
            };
            var ratings=pool.invokeAll(List.of(rate,rate),15,TimeUnit.SECONDS);
            assertEquals(List.of(200,409),ratings.stream().map(f->{try{return f.get();}catch(Exception e){throw new RuntimeException(e);}}).sorted().toList());
            assertEquals(1,jdbc.queryForObject("SELECT streak FROM recall_review_schedules WHERE question_id=1001",Integer.class));
            assertEquals("ASSESSED",service.get(id).status());
        } finally {pool.shutdownNow();assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS));}
    }
}
