import com.sun.jdi.*;
import com.sun.jdi.event.*;
import com.sun.jdi.request.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

public class FlowProbe {
    static String value(Value v) {
        if (v instanceof ArrayReference a) return "["+String.join(";",a.getValues().stream().map(String::valueOf).toList())+"]";
        if (v instanceof ObjectReference o) return o.referenceType().name();
        return String.valueOf(v);
    }
    static void snapshot(String mark, LocatableEvent e, String detail) throws Exception {
        var frames = new ArrayList<String>();
        for (var frame : e.thread().frames()) {
            var loc = frame.location();
            if (!loc.declaringType().name().equals("FlowDemo")) continue;
            var vars = new TreeMap<String,String>();
            for (var v : frame.visibleVariables()) if (!v.name().equals("args")) vars.put(v.name(),value(frame.getValue(v)));
            frames.add(loc.method().name()+"@"+loc.lineNumber()+":"+String.join(",",vars.entrySet().stream().map(x->x.getKey()+"="+x.getValue()).toList()));
        }
        System.out.println(mark+"\t"+e.location().lineNumber()+"\t"+String.join("|",frames)+"\t"+detail);
    }
    public static void main(String[] args) throws Exception {
        if (args.length!=1 || !Set.of("loop","recursion","exception").contains(args[0])) throw new IllegalArgumentException("fixed mode required");
        var lines=Files.readAllLines(Path.of("FlowDemo.java"));
        var marks=new HashMap<Integer,String>();
        for(int i=0;i<lines.size();i++){int p=lines.get(i).indexOf("// @");if(p>=0)marks.put(i+1,lines.get(i).substring(p+4).trim());}
        var connector=Bootstrap.virtualMachineManager().defaultConnector();
        var params=connector.defaultArguments();params.get("main").setValue("FlowDemo "+args[0]);params.get("options").setValue("-cp .");
        var vm=connector.launch(params);
        try {
            var manager=vm.eventRequestManager();var prepare=manager.createClassPrepareRequest();prepare.addClassFilter("FlowDemo");prepare.setSuspendPolicy(EventRequest.SUSPEND_ALL);prepare.enable();
            var exceptions=manager.createExceptionRequest(null,true,true);exceptions.addClassFilter("FlowDemo");exceptions.setSuspendPolicy(EventRequest.SUSPEND_ALL);exceptions.enable();
            boolean done=false;int steps=0;
            while(!done){
                var events=vm.eventQueue().remove(5000);if(events==null)throw new IllegalStateException("debug timeout");
                for(var event:events){
                    if(event instanceof ClassPrepareEvent e){
                        var seen=new HashSet<Location>();for(var loc:e.referenceType().allLineLocations())if(marks.containsKey(loc.lineNumber())&&seen.add(loc)){var bp=manager.createBreakpointRequest(loc);bp.setSuspendPolicy(EventRequest.SUSPEND_ALL);bp.enable();}
                    }else if(event instanceof BreakpointEvent e){
                        if(++steps>100)throw new IllegalStateException("too many events");snapshot(marks.get(e.location().lineNumber()),e,"");
                    }else if(event instanceof ExceptionEvent e){
                        if(++steps>100)throw new IllegalStateException("too many events");var handler=e.catchLocation();snapshot("exceptionThrown",e,e.exception().referenceType().name()+";handler="+(handler==null?"none":handler.method().name()+"@"+handler.lineNumber()));
                    }else if(event instanceof VMDeathEvent||event instanceof VMDisconnectEvent)done=true;
                }
                if(!done)events.resume();
            }
            if(!vm.process().waitFor(5,TimeUnit.SECONDS)||vm.process().exitValue()!=0)throw new IllegalStateException("target failed");
            for(String line:new String(vm.process().getInputStream().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).lines().toList())System.out.println("OUT\t"+line);
        }finally{try{vm.dispose();}catch(VMDisconnectedException ignored){}vm.process().destroyForcibly();}
    }
}
