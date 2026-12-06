package com.example.studycoach.workbench;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.util.*;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api/workbench/mysql-course")
public class MysqlCourseController {
    private final JdbcTemplate jdbc;
    private final MysqlCourseEngine engine;
    private final MysqlMutationEngine mutation;
    private final List<Unit> units;
    private final Map<String,Suite> suites;
    public MysqlCourseController(JdbcTemplate jdbc,MysqlCourseEngine engine,MysqlMutationEngine mutation,ObjectMapper mapper)throws IOException{
        this.jdbc=jdbc;this.engine=engine;this.mutation=mutation;
        try(var in=new ClassPathResource("mysql-course/catalog.json").getInputStream()){
            units=List.copyOf(mapper.readValue(in,new TypeReference<List<Unit>>(){}));
        }
        try(var in=new ClassPathResource("mysql-course/tests.json").getInputStream()){
            suites=Map.copyOf(mapper.readValue(in,new TypeReference<Map<String,Suite>>(){}));
        }
        if(units.stream().map(Unit::id).distinct().count()!=units.size()||suites.keySet().stream().anyMatch(id->units.stream().noneMatch(u->u.id().equals(id))))throw new IllegalStateException("Invalid MySQL course catalog");
    }
    @GetMapping public ResponseEntity<Catalog> catalog(){
        Set<String> read=new HashSet<>(jdbc.queryForList("SELECT unit_id FROM mysql_course_reading",String.class));
        Map<String,Score> scores=new HashMap<>();
        jdbc.query("""
            SELECT unit_id,revision,passed,total,attempts FROM (
              SELECT unit_id,revision,passed,total,COUNT(*) OVER(PARTITION BY unit_id,revision) attempts,
              ROW_NUMBER() OVER(PARTITION BY unit_id,revision ORDER BY id DESC) rn
              FROM mysql_course_attempts
            ) ranked WHERE rn=1
            """,rs->{
            String id=rs.getString("unit_id"),rev=rs.getString("revision");
            if(units.stream().anyMatch(u->u.id().equals(id)&&u.revision().equals(rev)))
                scores.put(id,new Score(rs.getInt("passed"),rs.getInt("total"),rs.getLong("attempts")));
        });
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new Catalog(engine.enabled(),units.stream().map(u->new View(u,read.contains(u.id()),scores.get(u.id()),suites.containsKey(u.id()))).toList()));
    }
    @PutMapping("/{id}/read") public ResponseEntity<Void> read(@PathVariable String id){
        find(id);jdbc.update("MERGE INTO mysql_course_reading(unit_id) KEY(unit_id) VALUES(?)",id);return ResponseEntity.noContent().build();
    }
    @PostMapping("/{id}/run") public ResponseEntity<Result> run(@PathVariable String id,@Valid @RequestBody Request req){
        Unit u=find(id);Suite suite=suites.get(id);
        if(suite==null)throw new ResponseStatusException(NOT_FOUND);
        if(!u.revision().equals(req.revision()))throw new ResponseStatusException(CONFLICT);
        var actual=engine.run(req.sql(),false);
        boolean a=suite.a().equals(actual);
        if(!req.submit())return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new Result(a?1:0,1,false,actual,suite.a(),a?"공개 데이터 통과":"공개 데이터 불일치"));
        var other=engine.run(req.sql(),true);
        int passed=(a?1:0)+(suite.b().equals(other)?1:0);
        jdbc.update("INSERT INTO mysql_course_attempts(unit_id,revision,passed,total) VALUES(?,?,?,2)",id,u.revision(),passed);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new Result(passed,2,true,actual,suite.a(),passed==2?"두 데이터셋 통과":"다른 데이터 조건도 확인하세요. 비공개 데이터 결과는 표시하지 않습니다."));
    }
    @PostMapping("/{id}/mutation") public ResponseEntity<MutationResult> mutate(@PathVariable String id,@Valid @RequestBody Request req){
        Unit u=find(id);if(!MysqlMutationEngine.supports(id))throw new ResponseStatusException(NOT_FOUND);
        if(!u.revision().equals(req.revision()))throw new ResponseStatusException(CONFLICT);
        var a=mutation.run(id,req.sql(),false);int passed=a.passed()?1:0;
        if(req.submit()) {var b=mutation.run(id,req.sql(),true);passed+=b.passed()?1:0;jdbc.update("INSERT INTO mysql_course_attempts(unit_id,revision,passed,total) VALUES(?,?,?,2)",id,u.revision(),passed);}
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new MutationResult(passed,req.submit()?2:1,req.submit(),a.observations()));
    }
    public record MutationResult(int passed,int total,boolean saved,List<String> observations){}
    Unit find(String id){return units.stream().filter(u->u.id().equals(id)).findFirst().orElseThrow(()->new ResponseStatusException(NOT_FOUND));}
    public record Unit(String id,String title,String whyLearn,String whyUse,String mechanism,String code,String application,String aiEra,String pitfall,String exercise,String starter,String sourceUrl,String verify,String revision){}
    public record Suite(List<List<String>> a,List<List<String>> b){}
    public record View(Unit unit,boolean read,Score latest,boolean gradable){}
    public record Score(int passed,int total,long attempts){}
    public record Catalog(boolean enabled,List<View> units){}
    public record Request(@NotBlank @Size(max=5000) String sql,@NotBlank @Size(max=80) String revision,@NotNull Boolean submit){}
    public record Result(int passed,int total,boolean saved,List<List<String>> actual,List<List<String>> expected,String feedback){}
}
