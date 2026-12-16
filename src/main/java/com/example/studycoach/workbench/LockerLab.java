package com.example.studycoach.workbench;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.BAD_REQUEST;

/** Stateless practice. All compilation, execution and test report parsing stay in the judge. */
@RestController
@RequestMapping("/api/workbench/locker-lab")
public class LockerLab {
    private static String resource(String name) {
        try {
            return new ClassPathResource("locker/"+name).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
    static final String SCRIPT=resource("run.sh").replace("\r\n","\n");
    private static final String MODEL=resource("Locker.java");
    private static final String CONTRACT=resource("LockerApiTest.java");
    private static final String INSPECT=resource("Inspect.java");
    private static final List<String> API_CASES=List.of("create","repeat","absent","reuse","caseSensitive");
    private static final Pattern ROW=Pattern.compile("([A-Za-z][A-Za-z0-9]{0,99})[|](PASS|FAIL|ERROR)[|](0|[1-9][0-9]{0,3})");
    private final SpringProjectRunner runner;
    public LockerLab(SpringProjectRunner runner){this.runner=runner;}

    public enum Mode { JUNIT, API }
    public record Request(@NotNull Mode mode,@NotBlank @Size(max=8000) String code){}
    public record Stage(String id,String status,Integer line){}
    public record Result(String status,Integer line,List<Stage> stages){}
    record Report(String status,Integer line,Map<String,Stage> tests) {
        static Report unscored(){return new Report("UNSCORED",null,Map.of());}
        Stage summary(String id) {
            for (String status:List.of("ERROR","FAIL","PASS"))
                for (var test:tests.values()) if (test.status().equals(status))
                    return new Stage(id,status,test.line());
            throw new IllegalStateException();
        }
    }
    record Job(Mode mode,String source,String test) {
        byte[] input(){
            var data=new StringBuilder(mode.name()).append('\n');
            for(String file:List.of(source,test,INSPECT))
                data.append(Base64.getEncoder().encodeToString(file.getBytes(StandardCharsets.UTF_8))).append('\n');
            return data.toString().getBytes(StandardCharsets.US_ASCII);
        }
        private Integer location(String raw){
            int n=Integer.parseInt(raw);
            return n>0 && n<=(mode==Mode.API?source:test).lines().count()?n:null;
        }
        Report parse(String output){
            String raw=output.strip();
            if(raw.matches("BUILD_ERROR[|][0-9]{1,4}"))
                return new Report("BUILD_ERROR",location(raw.substring(12)),Map.of());
            var cases=new TreeMap<String,Stage>();
            for(String row:raw.split("\\R")){
                var m=ROW.matcher(row);
                if(!m.matches()||cases.size()>=10||cases.containsKey(m.group(1)))return Report.unscored();
                var stage=new Stage(m.group(1),m.group(2),location(m.group(3)));
                cases.put(stage.id(),stage);
            }
            if(mode==Mode.API&&!cases.keySet().equals(Set.copyOf(API_CASES)))return Report.unscored();
            return new Report("COMPLETE",null,cases);
        }
    }

    private static String mutate(String fault) {
        String original=fault.equals("duplicate")?"return parcels.add(id);":"return parcels.remove(id);";
        String replacement=switch(fault){
            case "duplicate" -> "parcels.add(id); return true;";
            case "missing" -> "parcels.remove(id); return true;";
            case "collateral" -> "if(!parcels.remove(id)) return false; parcels.clear(); return true;";
            default -> throw new IllegalArgumentException();
        };
        if(MODEL.indexOf(original)<0||MODEL.indexOf(original)!=MODEL.lastIndexOf(original))
            throw new IllegalStateException("Expected exactly one mutation point");
        return MODEL.replace(original,replacement);
    }

    @GetMapping public Map<String,Boolean> setup(){return Map.of("enabled",runner.enabled());}

    @PostMapping public Result run(@Valid @RequestBody Request request){
        String code=request.code();
        if(code.getBytes(StandardCharsets.UTF_8).length>8000)throw new ResponseStatusException(BAD_REQUEST);
        if(request.mode()==Mode.API){
            Report r=runner.locker(new Job(Mode.API,code,CONTRACT));
            return new Result(r.status(),r.line(),r.tests().isEmpty()?List.of():API_CASES.stream().map(r.tests()::get).toList());
        }
        var stages=new ArrayList<Stage>();
        Report reference=runner.locker(new Job(Mode.JUNIT,MODEL,code));
        if(reference.tests().isEmpty())return new Result(reference.status(),reference.line(),List.of());
        Stage baseline=reference.summary("reference");
        stages.add(baseline);
        if(baseline.status().equals("PASS")){
            for(String fault:List.of("duplicate","missing","collateral")){
                Report result=runner.locker(new Job(Mode.JUNIT,mutate(fault),code));
                if(!result.status().equals("COMPLETE")||!result.tests().keySet().equals(reference.tests().keySet()))
                    return new Result("UNSCORED",null,List.of());
                stages.add(result.summary(fault));
            }
        }
        return new Result("COMPLETE",null,List.copyOf(stages));
    }
}
