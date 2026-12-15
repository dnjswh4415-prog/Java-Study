import com.sun.jdi.*;
import com.sun.jdi.event.*;
import com.sun.jdi.request.EventRequest;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Runs entirely inside the disposable judge. Never invokes learner methods to format values. */
public final class TraceWorker {
    private static final Map<Long,Integer> identities = new HashMap<>();
    private static final int MAX_STEPS = 32;
    private static int steps, bytes;

    static String value(Value v) {
        if (v == null) return "null";
        if (v instanceof CharValue c) return "char(" + (int)c.value() + ")";
        if (v instanceof PrimitiveValue) return v.toString();
        ObjectReference o = (ObjectReference)v;
        int id = identities.computeIfAbsent(o.uniqueID(), ignored -> identities.size()+1);
        return "O"+id+(o instanceof ArrayReference a ? "[length="+a.length()+"]" : "");
    }
    static String name(String text) {
        return text.codePoints().limit(32).allMatch(Character::isJavaIdentifierPart)
                && text.length()<=32 ? text : "…";
    }
    // Breadth first, with frame roots first. Never follow library internals or call getters.
    static final class Heap {
        private final List<ObjectReference> objects = new ArrayList<>(3);
        private boolean limited;

        String observe(Value raw) {
            String display=value(raw);
            if (raw instanceof ObjectReference o && !(o instanceof ArrayReference)
                    && !objects.contains(o) && fromSource(o.referenceType())) {
                if (objects.size()<3) objects.add(o);
                else limited=true;
            }
            return display;
        }
        static boolean fromSource(ReferenceType type) {
            try { return type.name().indexOf('.')<0 && type.sourceName().equals("Main.java"); }
            catch(AbsentInformationException ignored) { return false; }
        }
        String snapshot() {
            var rows=new StringJoiner("\t");
            for (int i=0;i<objects.size();i++) {
                var object=objects.get(i);
                var type=object.referenceType();
                var data=new StringJoiner("|");
                data.add(value(object)).add(name(type.name()));
                int count=0;
                for(var field:type.allFields()) {
                    if(field.isStatic() || field.isSynthetic() || !fromSource(field.declaringType())) continue;
                    if(++count>4){limited=true;break;}
                    String key=name(field.name());
                    if(!field.declaringType().equals(type))key=name(field.declaringType().name())+"."+key;
                    if(key.contains("…")){limited=true;continue;}
                    data.add(key+"="+observe(object.getValue(field)));
                }
                rows.add(data.toString());
            }
            return (limited?"#!":"#")+(rows.length()>0?"\t"+rows:"");
        }
    }
    static boolean record(ThreadReference thread) throws Exception {
        var heap=new Heap();
        var fields = new StringJoiner("\t");
        for (var frame : thread.frames(0,Math.min(thread.frameCount(),5))) {
            var location = frame.location();
            if (!location.declaringType().name().startsWith("Main") || location.lineNumber()<1) continue;
            var values = new StringJoiner(", ");
            var self = frame.thisObject();
            if (self!=null) values.add("this="+heap.observe(self));
            int count=0;
            for (var variable : frame.visibleVariables()) {
                if (++count>6) { values.add("…"); break; }
                values.add(name(variable.name())+"="+heap.observe(frame.getValue(variable)));
            }
            String method=location.method().name();
            fields.add(location.lineNumber()+"|"+(method.equals("<init>")?"new":name(method))+"|"+values);
        }
        if (fields.length()==0) return true;
        String row=fields+"\t"+heap.snapshot();
        bytes+=row.getBytes(StandardCharsets.UTF_8).length+1;
        if (bytes>3850) return false;
        System.out.println(row);
        return ++steps<MAX_STEPS;
    }
    static void discard(InputStream stream) {
        Thread.startVirtualThread(()->{
            try(stream){stream.transferTo(OutputStream.nullOutputStream());}
            catch(IOException ignored){}
        });
    }
    public static void main(String[] args) throws Exception {
        var connector=Bootstrap.virtualMachineManager().defaultConnector();
        var options=connector.defaultArguments();
        options.get("main").setValue("Main");
        options.get("options").setValue("-Xmx64m -XX:ActiveProcessorCount=1 -XX:+UseSerialGC -cp /tmp");
        var vm=connector.launch(options);
        var process=vm.process();
        try {
            discard(process.getInputStream());
            discard(process.getErrorStream());
            try(var stream=process.getOutputStream()){
                stream.write(System.getenv("TEST_INPUT").getBytes(StandardCharsets.UTF_8));
            }
            var manager=vm.eventRequestManager();
            var prepare=manager.createClassPrepareRequest();
            prepare.addClassFilter("Main*");
            prepare.setSuspendPolicy(EventRequest.SUSPEND_ALL);
            prepare.enable();
            while(true){
                var events=vm.eventQueue().remove(5000);
                if(events==null){System.out.println("STOP");return;}
                for(var event:events){
                    if(event instanceof ClassPrepareEvent ready){
                        var type=ready.referenceType();
                        if(!type.sourceName().equals("Main.java"))continue;
                        var seen=new HashSet<String>();
                        for(var loc:type.allLineLocations()){
                            if(!seen.add(loc.method().name()+loc.method().signature()+":"+loc.lineNumber()))continue;
                            var bp=manager.createBreakpointRequest(loc);
                            bp.setSuspendPolicy(EventRequest.SUSPEND_ALL);
                            bp.enable();
                        }
                    }else if(event instanceof BreakpointEvent bp){
                        if(!record(bp.thread())){System.out.println("LIMIT");return;}
                    }else if(event instanceof VMDeathEvent || event instanceof VMDisconnectEvent){
                        boolean normal=process.waitFor(2,TimeUnit.SECONDS)&&process.exitValue()==0;
                        System.out.println(normal?"END":"STOP");
                        return;
                    }
                }
                events.resume();
            }
        } finally {
            process.destroyForcibly();
        }
    }
}
