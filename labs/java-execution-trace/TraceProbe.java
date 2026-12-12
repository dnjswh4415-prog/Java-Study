import com.sun.jdi.*;
import com.sun.jdi.connect.*;
import com.sun.jdi.event.*;
import com.sun.jdi.request.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

public class TraceProbe {
    public static void main(String[] args) throws Exception {
        var lines = Files.readAllLines(Path.of(args[0]));
        var marks = new HashMap<Integer,String>();
        for (int i=0;i<lines.size();i++) {
            int p=lines.get(i).indexOf("// @");
            if(p>=0) marks.put(i+1,lines.get(i).substring(p+4).trim());
        }
        var connector=Bootstrap.virtualMachineManager().defaultConnector();
        var params=connector.defaultArguments();
        params.get("main").setValue("DispatchDemo "+args[1]);
        params.get("options").setValue("-cp .");
        var vm=connector.launch(params);
        try {
            var manager=vm.eventRequestManager();
            var prepare=manager.createClassPrepareRequest();
            prepare.addClassFilter("DispatchDemo*");
            prepare.setSuspendPolicy(EventRequest.SUSPEND_ALL);
            prepare.enable();
            boolean done=false;
            while(!done){
                var events=vm.eventQueue().remove(5000);
                if(events==null) throw new IllegalStateException("debug event timeout");
                for(var event:events){
                    if(event instanceof ClassPrepareEvent e){
                        var seen=new HashSet<Location>();
                        for(var loc:e.referenceType().allLineLocations()){
                            if(marks.containsKey(loc.lineNumber())&&seen.add(loc)){
                                var bp=manager.createBreakpointRequest(loc);
                                bp.setSuspendPolicy(EventRequest.SUSPEND_ALL);bp.enable();
                            }
                        }
                    }else if(event instanceof BreakpointEvent e){
                        var frames=new ArrayList<String>();
                        for(var frame:e.thread().frames()){
                            var loc=frame.location();
                            if(!loc.declaringType().name().startsWith("DispatchDemo"))continue;
                            String name=loc.declaringType().name().replace("DispatchDemo$","").replace("DispatchDemo","Main");
                            frames.add(name+"."+loc.method().name()+"("+String.join(",",loc.method().argumentTypeNames()).replace("java.lang.","")+")@"+loc.lineNumber());
                        }
                        var frame=e.thread().frame(0);
                        var locals=new TreeMap<String,String>();
                        for(var var:frame.visibleVariables()){
                            if(var.name().equals("args"))continue;
                            Value v=frame.getValue(var);
                            locals.put(var.name(),v instanceof StringReference s?s.value():v instanceof ObjectReference o?o.referenceType().name().replace("DispatchDemo$",""):String.valueOf(v));
                        }
                        System.out.println(marks.get(e.location().lineNumber())+"\t"+e.location().lineNumber()+"\t"+String.join("|",frames)+"\t"+String.join("|",locals.entrySet().stream().map(x->x.getKey()+"="+x.getValue()).toList()));
                    }else if(event instanceof VMDeathEvent||event instanceof VMDisconnectEvent)done=true;
                }
                if(!done)events.resume();
            }
            if(!vm.process().waitFor(5,TimeUnit.SECONDS)||vm.process().exitValue()!=0)throw new IllegalStateException("target failed");
            for(String line:new String(vm.process().getInputStream().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).lines().toList())System.out.println("OUT\t"+line);
        }finally{try{vm.dispose();}catch(VMDisconnectedException ignored){}vm.process().destroyForcibly();}
    }
}
