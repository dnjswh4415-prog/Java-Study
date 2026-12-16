package com.example.studycoach.workbench;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LockerLabTest {
    private final SpringProjectRunner runner=mock(SpringProjectRunner.class);
    private final LockerLab lab=new LockerLab(runner);
    private final LockerLab.Job job=new LockerLab.Job(LockerLab.Mode.JUNIT,"","first\nsecond");
    private final LockerLab.Request request=new LockerLab.Request(LockerLab.Mode.JUNIT,job.test());

    @Test void rejectsMissingRepeatedSkippedAndMalformedReports(){
        for(String raw:new String[]{"","garbage","test|SKIP|0","a|PASS|0\na|FAIL|0","a|PASS|0\nsecret"})
            assertEquals("UNSCORED",job.parse(raw).status());
        assertEquals(2,job.parse("BUILD_ERROR|2").line());
        assertNull(job.parse("BUILD_ERROR|3").line());
        var api=new LockerLab.Job(LockerLab.Mode.API,"x","");
        assertEquals("UNSCORED",api.parse("create|PASS|0").status());
    }
    @Test void stopsOnBaselineFailureAndWithholdsUnexpectedNames(){
        when(runner.locker(any())).thenReturn(job.parse("customName|FAIL|2"));
        var report=lab.run(request);
        assertEquals(java.util.List.of(new LockerLab.Stage("reference","FAIL",2)),report.stages());
        verify(runner,times(1)).locker(any());
    }
    @Test void onlyCompareSameTestsAndDistinguishErrors(){
        var pass=job.parse("a|PASS|0");
        when(runner.locker(any())).thenReturn(pass,job.parse("a|FAIL|2"),job.parse("a|ERROR|1"),pass,
                pass,job.parse("b|FAIL|2"));
        var result=lab.run(request);
        assertEquals(java.util.List.of("PASS","FAIL","ERROR","PASS"),result.stages().stream().map(LockerLab.Stage::status).toList());
        assertEquals("UNSCORED",lab.run(request).status());
        verify(runner,times(6)).locker(any());
    }
    @Test void thirdMutantPreservesSuccessFlagButClearsRemainingItems(){
        var pass=job.parse("privateName|PASS|0");
        when(runner.locker(any())).thenReturn(pass,pass,pass,job.parse("privateName|FAIL|2"));
        var result=lab.run(request);
        assertEquals("COMPLETE",result.status());
        assertEquals(new LockerLab.Stage("collateral","FAIL",2),result.stages().get(3));
        assertFalse(result.toString().contains("privateName"));
        var jobs=org.mockito.ArgumentCaptor.forClass(LockerLab.Job.class);
        verify(runner,times(4)).locker(jobs.capture());
        assertEquals(4,jobs.getAllValues().stream().map(LockerLab.Job::source).distinct().count());
        assertTrue(jobs.getValue().source().contains("parcels.clear();"));
    }
    @Test void incompleteThirdRunDiscardsPartialEvidenceAndErrorOverridesFailure(){
        var pass=job.parse("one|PASS|0\ntwo|PASS|0");
        when(runner.locker(any())).thenReturn(pass,pass,pass,job.parse("one|FAIL|2"),
                pass,pass,pass,job.parse("one|FAIL|2\ntwo|ERROR|1"));
        assertEquals(new LockerLab.Result("UNSCORED",null,java.util.List.of()),lab.run(request));
        assertEquals(new LockerLab.Stage("collateral","ERROR",1),lab.run(request).stages().get(3));
    }
    @Test void disabledAndOversizedSubmissionsNeverStart(){
        assertThrows(ResponseStatusException.class,()->new LockerLab(new SpringProjectRunner(false)).run(request));
        assertThrows(ResponseStatusException.class,()->lab.run(new LockerLab.Request(LockerLab.Mode.API,"한".repeat(2667))));
        verifyNoInteractions(runner);
    }
}
