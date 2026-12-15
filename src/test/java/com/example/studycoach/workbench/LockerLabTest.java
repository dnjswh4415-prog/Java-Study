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
        when(runner.locker(any())).thenReturn(pass,job.parse("a|FAIL|2"),job.parse("a|ERROR|1"),
                pass,job.parse("b|FAIL|2"));
        var result=lab.run(request);
        assertEquals(java.util.List.of("PASS","FAIL","ERROR"),result.stages().stream().map(LockerLab.Stage::status).toList());
        assertEquals("UNSCORED",lab.run(request).status());
        verify(runner,times(5)).locker(any());
    }
    @Test void disabledAndOversizedSubmissionsNeverStart(){
        assertThrows(ResponseStatusException.class,()->new LockerLab(new SpringProjectRunner(false)).run(request));
        assertThrows(ResponseStatusException.class,()->lab.run(new LockerLab.Request(LockerLab.Mode.API,"한".repeat(2667))));
        verifyNoInteractions(runner);
    }
}
