package com.example.studycoach.workbench;

import com.example.studycoach.grader.DockerSandbox;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api/workbench/tasks")
public class JavaTraceController {
    private final WorkbenchCatalog catalog;
    private final DockerSandbox sandbox;
    public JavaTraceController(WorkbenchCatalog catalog,DockerSandbox sandbox){
        this.catalog=catalog;
        this.sandbox=sandbox;
    }
    public record Request(@NotBlank @Size(max=5000) String code,int sample){}
    public record Frame(int line,String method,String locals){}
    public record Instance(String id,String type,Map<String,String> fields){}
    public record Heap(boolean observed,boolean limited,List<Instance> objects){}
    public record Trace(String status,List<List<Frame>> steps,List<Heap> heaps){}

    @PostMapping("/{id}/trace")
    public Trace trace(@PathVariable long id,@Valid @RequestBody Request request){
        var task=catalog.task(id);
        if(!"JAVA".equals(task.language())||request.sample()<1||request.sample()>task.samples().size()
                ||request.code().getBytes(StandardCharsets.UTF_8).length>5000)
            throw new ResponseStatusException(BAD_REQUEST);
        var result=sandbox.trace(request.code(),task.samples().get(request.sample()-1).input());
        if(result.exitCode()!=0)return unavailable();
        return parse(result.output(),request.code().lines().count());
    }

    // Container output is untrusted. Keep it out of grading, coaching and persistence.
    static Trace parse(String output,long lines){
        if(output==null||output.getBytes(StandardCharsets.UTF_8).length>4096)return unavailable();
        var rows=output.lines().toList();
        if(rows.size()<2||rows.size()>33||!Set.of("END","STOP","LIMIT").contains(rows.getLast()))return unavailable();
        var steps=new ArrayList<List<Frame>>();
        var heaps=new ArrayList<Heap>();
        for(String row:rows.subList(0,rows.size()-1)){
            var stack=new ArrayList<Frame>();
            var objects=new ArrayList<Instance>();
            boolean observed=false, limited=false;
            for(String frame:row.split("\\t",-1)){
                if(frame.equals("#")||frame.equals("#!")){
                    if(observed||stack.isEmpty())return unavailable();
                    observed=true;
                    limited=frame.equals("#!");
                    continue;
                }
                if(observed){
                    var instance=readInstance(frame);
                    if(instance==null||objects.size()>=3||
                       objects.stream().anyMatch(o->o.id().equals(instance.id())))return unavailable();
                    objects.add(instance);
                    continue;
                }
                var parts=frame.split("\\|",-1);
                if(stack.size()>=5||parts.length!=3||!parts[0].matches("[1-9][0-9]{0,3}")
                        ||parts[1].isBlank()||parts[1].length()>32||parts[2].length()>800
                        ||frame.codePoints().anyMatch(Character::isISOControl))return unavailable();
                int line=Integer.parseInt(parts[0]);
                if(line>lines)return unavailable();
                stack.add(new Frame(line,parts[1],parts[2]));
            }
            heaps.add(new Heap(observed,limited,List.copyOf(objects)));
            steps.add(List.copyOf(stack));
        }
        return new Trace(rows.getLast(),List.copyOf(steps),List.copyOf(heaps));
    }
    private static Instance readInstance(String row){
        var parts=row.split("\\|",-1);
        if(parts.length<2||parts.length>6||!parts[0].matches("O[1-9][0-9]{0,3}")||
           !parts[1].matches("[\\p{javaJavaIdentifierPart}…]{1,32}"))return null;
        var values=new LinkedHashMap<String,String>();
        for(int i=2;i<parts.length;i++){
            int pos=parts[i].indexOf('=');
            if(pos<1)return null;
            var key=parts[i].substring(0,pos);
            var value=parts[i].substring(pos+1);
            if(!key.matches("[\\p{javaJavaIdentifierPart}]{1,32}(?:\\.[\\p{javaJavaIdentifierPart}]{1,32})?")
                || !value.matches("null|true|false|NaN|-?Infinity|char\\([0-9]{1,5}\\)|O[1-9][0-9]{0,3}(?:\\[length=[0-9]{1,10}\\])?|-?[0-9]{1,20}(?:\\.[0-9]{1,20})?(?:E-?[0-9]{1,3})?")
                || values.putIfAbsent(key,value)!=null)return null;
        }
        return new Instance(parts[0],parts[1],Collections.unmodifiableMap(values));
    }
    private static Trace unavailable(){return new Trace("UNAVAILABLE",List.of(),List.of());}
}
