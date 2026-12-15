package com.example.studycoach.workbench;

import com.example.studycoach.grader.DockerSandbox;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JavaTraceTest {
    static final String SOURCE="""
        public class Main {
            static int plus(int n) {
                int x = n + 1;
                return x;
            }
            public static void main(String[] args) {
                var in = new java.util.Scanner(System.in);
                int size = in.nextLine().length();
                int answer = plus(size);
                System.out.println("FAKE_OUTPUT" + answer);
            }
        }
        """;
    @Test void onlyJavaPublicSamplesAndValidFrames()throws Exception{
        var box=mock(DockerSandbox.class);
        var catalog=new WorkbenchCatalog(new ObjectMapper());
        var controller=new JavaTraceController(catalog,box);
        for(int n:new int[]{0,3})assertThrows(ResponseStatusException.class,
            ()->controller.trace(1101,new JavaTraceController.Request(SOURCE,n)));
        assertThrows(ResponseStatusException.class,()->controller.trace(2101,new JavaTraceController.Request(SOURCE,1)));
        assertThrows(ResponseStatusException.class,()->controller.trace(1101,new JavaTraceController.Request("가".repeat(1700),1)));
        verifyNoInteractions(box);
        when(box.trace(SOURCE,"Java\njava\n")).thenReturn(new DockerSandbox.RunResult(0,"3|plus|n=4\t9|main|size=4\nEND"));
        var result=controller.trace(1101,new JavaTraceController.Request(SOURCE,2));
        assertEquals(2,result.steps().getFirst().size());
        verify(box).trace(SOURCE,"Java\njava\n");
        for(String bad:new String[]{"END","1|a|\n","0|main|\nEND","123|m|\nEND","1|m|x|y\nSTOP","1|m|\n".repeat(33)+"LIMIT"})
            assertEquals("UNAVAILABLE",JavaTraceController.parse(bad,10).status());
    }
    @Test @EnabledIfEnvironmentVariable(named="GRADER_SMOKE",matches="true")
    void observesOnlyDebuggerFramesInsideTheJudge(){
        var box=new DockerSandbox(true);
        var result=box.trace(SOURCE,"java\njava\n");
        assertEquals(0,result.exitCode(),result.output());
        var trace=JavaTraceController.parse(result.output(),SOURCE.lines().count());
        assertEquals("END",trace.status(),result.output());
        assertFalse(result.output().contains("FAKE_OUTPUT"));
        assertTrue(trace.steps().stream().anyMatch(stack->stack.size()==2 &&
            stack.getFirst().method().equals("plus")&&stack.getFirst().locals().contains("x=5")
            && stack.getLast().line()==9 && stack.getLast().locals().contains("size=4")),result.output());
        var loop=box.trace("class Main { public static void main(String[] a) {\nint i=0;\nwhile(i<1000){\ni++;\n}\n}}","");
        assertEquals("LIMIT",JavaTraceController.parse(loop.output(),6).status(),loop.output());
    }

    @Test void rejectsMalformedHeapAndSupportsStackOnlyImages(){
        String frame="1|main|a=O2";
        var old=JavaTraceController.parse(frame+"\nEND",1);
        assertFalse(old.heaps().getFirst().observed());
        String prefix=frame+"\t#!\t";
        String object="O2|Main$Box|qty=2|parent=O2";
        var current=JavaTraceController.parse(prefix+object+"\nEND",1);
        assertTrue(current.heaps().getFirst().limited());
        assertEquals("O2",current.heaps().getFirst().objects().getFirst().fields().get("parent"));
        for(String invalid:new String[]{object+"\t"+object,object+"|qty=0",object+"|x=bad",object+"|a=2|b=3|c=4",
                "#", "O0|Box", "O2|Box|a=O1\tO3|Box\tO4|Box\tO5|Box"})
            assertEquals("UNAVAILABLE",JavaTraceController.parse(prefix+invalid+"\nEND",1).status());
    }

    @Test @EnabledIfEnvironmentVariable(named="GRADER_SMOKE",matches="true")
    void tracesAliasesCyclesAndReassignmentWithoutCallingLearnerMethods(){
        String code="""
            public class Main {
                static class Box {
                    static int hidden = 100;
                    int qty;
                    Box next;
                    public String toString() { throw new AssertionError(); }
                }
                public static void main(String[] args) {
                    Box order = new Box();
                    Box alias = order;
                    alias.qty = 5;
                    order.next = order;
                    alias = new Box();
                    order.next = alias;
                    alias.qty = 9;
                    System.out.println(order.qty);
                }
            }
            """;
        var result=new DockerSandbox(true).trace(code,"");
        var trace=JavaTraceController.parse(result.output(),code.lines().count());
        assertEquals("END",trace.status(),result.output());
        assertEquals(trace.steps().size(),trace.heaps().size());
        for(int line:new int[]{11,12,13,14,15,16}){
            int i=0;
            while(i<trace.steps().size()&&trace.steps().get(i).getFirst().line()!=line)i++;
            assertTrue(i<trace.steps().size(),result.output());
            var objects=trace.heaps().get(i).objects();
            assertEquals(line<14?1:2,objects.size(),result.output());
            var original=objects.getFirst();
            assertEquals(line==11?"0":"5",original.fields().get("qty"));
            assertFalse(original.fields().containsKey("hidden"));
            assertEquals(line<13?"null":line<15?original.id():objects.getLast().id(),original.fields().get("next"));
            assertTrue(trace.steps().get(i).getFirst().locals().contains("alias="+objects.getLast().id()));
            if(line>=14)assertEquals(line==16?"9":"0",objects.getLast().fields().get("qty"));
        }
    }
}
