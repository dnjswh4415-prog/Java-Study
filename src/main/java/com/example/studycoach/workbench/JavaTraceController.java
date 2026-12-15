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
    public record Trace(String status,List<List<Frame>> steps){}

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
        if(output==null||output.length()>4096)return unavailable();
        var rows=output.lines().toList();
        if(rows.size()<2||rows.size()>33||!Set.of("END","STOP","LIMIT").contains(rows.getLast()))return unavailable();
        var steps=new ArrayList<List<Frame>>();
        for(String row:rows.subList(0,rows.size()-1)){
            var stack=new ArrayList<Frame>();
            for(String frame:row.split("\\t",-1)){
                var parts=frame.split("\\|",-1);
                if(stack.size()>=5||parts.length!=3||!parts[0].matches("[1-9][0-9]{0,3}")
                        ||parts[1].isBlank()||parts[1].length()>32||parts[2].length()>800
                        ||frame.codePoints().anyMatch(Character::isISOControl))return unavailable();
                int line=Integer.parseInt(parts[0]);
                if(line>lines)return unavailable();
                stack.add(new Frame(line,parts[1],parts[2]));
            }
            steps.add(List.copyOf(stack));
        }
        return new Trace(rows.getLast(),List.copyOf(steps));
    }
    private static Trace unavailable(){return new Trace("UNAVAILABLE",List.of());}
}
