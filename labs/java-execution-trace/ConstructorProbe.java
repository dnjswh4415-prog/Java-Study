import com.sun.jdi.*;
import com.sun.jdi.event.*;
import com.sun.jdi.request.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

public class ConstructorProbe {
    static String demo="ConstructorDemo";
    static final Map<Long,String> ids=new LinkedHashMap<>();
    static final Map<String,ObjectReference> visible=new TreeMap<>();
    static String value(Value v){
        if(v instanceof ObjectReference o && o.referenceType().name().startsWith(demo+"$")){
            String id=ids.computeIfAbsent(o.uniqueID(),k->"O"+(ids.size()+1));
            visible.put(id,o);return id;
        }
        return String.valueOf(v);
    }
    public static void main(String[] args)throws Exception{
        if(args.length!=0){
            if(args.length!=1||!Set.of("ignore","assign","update").contains(args[0]))throw new IllegalArgumentException();
            demo="ParameterDemo";
        }
        var lines=Files.readAllLines(Path.of(demo+".java"));
        var marks=new HashMap<Integer,String>();
        for(int i=0;i<lines.size();i++){int p=lines.get(i).indexOf("// @");if(p>=0)marks.put(i+1,lines.get(i).substring(p+4).trim());}
        var connector=Bootstrap.virtualMachineManager().defaultConnector();
        var params=connector.defaultArguments();params.get("main").setValue(args.length==0?demo:demo+" "+args[0]);params.get("options").setValue("-cp .");
        var vm=connector.launch(params);
        try{
            var manager=vm.eventRequestManager();var prepare=manager.createClassPrepareRequest();prepare.addClassFilter(demo+"*");prepare.setSuspendPolicy(EventRequest.SUSPEND_ALL);prepare.enable();
            boolean done=false;int steps=0;
            while(!done){
                var events=vm.eventQueue().remove(5000);if(events==null)throw new IllegalStateException("debug timeout");
                for(var event:events){
                    if(event instanceof ClassPrepareEvent e){
                        var seen=new HashSet<Location>();for(var loc:e.referenceType().allLineLocations())if(marks.containsKey(loc.lineNumber())&&seen.add(loc)){var bp=manager.createBreakpointRequest(loc);bp.setSuspendPolicy(EventRequest.SUSPEND_ALL);bp.enable();}
                    }else if(event instanceof BreakpointEvent e){
                        if(++steps>100)throw new IllegalStateException("too many steps");
                        visible.clear();var frames=new ArrayList<String>();
                        for(var frame:e.thread().frames()){
                            var loc=frame.location();if(!loc.declaringType().name().startsWith(demo))continue;
                            var vars=new TreeMap<String,String>();
                            if(frame.thisObject()!=null)vars.put("this",value(frame.thisObject()));
                            for(var var:frame.visibleVariables())if(!var.name().equals("args"))vars.put(var.name(),value(frame.getValue(var)));
                            String type=loc.declaringType().name().replace(demo+"$","").replace(demo,"Main");
                            frames.add(type+"."+loc.method().name()+"("+String.join(",",loc.method().argumentTypeNames())+")@"+loc.lineNumber()+":"+String.join(",",vars.entrySet().stream().map(x->x.getKey()+"="+x.getValue()).toList()));
                        }
                        var objects=new ArrayList<String>();
                        for(var item:visible.entrySet()){
                            var o=item.getValue();var fields=new TreeMap<String,String>();
                            for(var f:o.referenceType().allFields())if(!f.isStatic())fields.put(f.name(),String.valueOf(o.getValue(f)));
                            objects.add(item.getKey()+":"+o.referenceType().name().replace(demo+"$","")+":"+String.join(",",fields.entrySet().stream().map(x->x.getKey()+"="+x.getValue()).toList()));
                        }
                        System.out.println(marks.get(e.location().lineNumber())+"\t"+e.location().lineNumber()+"\t"+String.join("|",frames)+"\t"+String.join("|",objects));
                    }else if(event instanceof VMDeathEvent||event instanceof VMDisconnectEvent)done=true;
                }
                if(!done)events.resume();
            }
            if(!vm.process().waitFor(5,TimeUnit.SECONDS)||vm.process().exitValue()!=0)throw new IllegalStateException("target failed");
            for(String line:new String(vm.process().getInputStream().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).lines().toList())System.out.println("OUT\t"+line);
        }finally{try{vm.dispose();}catch(VMDisconnectedException ignored){}vm.process().destroyForcibly();}
    }
}
