package com.example.studycoach.workbench;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.util.*;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api/workbench/spring-course")
public class SpringCourseController {
    private final JdbcTemplate jdbc;
    private final List<Unit> units;
    public SpringCourseController(JdbcTemplate jdbc,ObjectMapper mapper) throws IOException {
        this.jdbc=jdbc;
        try(var in=new ClassPathResource("spring-course/catalog.json").getInputStream()){
            units=List.copyOf(mapper.readValue(in,new TypeReference<List<Unit>>(){}));
        }
        var ids=new HashSet<String>();
        for(var u:units) if(!ids.add(u.id()) || u.options().size()!=3 || u.correct()<0 || u.correct()>=u.options().size()
                || !u.sourceUrl().startsWith("https://docs.spring.io/")) throw new IllegalStateException("Invalid Spring course unit");
    }
    @GetMapping
    public ResponseEntity<List<View>> catalog(){
        var marked=new HashSet<>(jdbc.queryForList("SELECT unit_id FROM spring_course_reading",String.class));
        var latest=new HashMap<String,Attempt>();
        jdbc.query("""
            SELECT unit_id,revision,choice,is_correct,attempts FROM (
                SELECT unit_id,revision,choice,is_correct,COUNT(*) OVER(PARTITION BY unit_id,revision) AS attempts,
                ROW_NUMBER() OVER(PARTITION BY unit_id,revision ORDER BY id DESC) AS rn
                FROM spring_course_attempts
            ) ranked WHERE rn=1
            """, rs->{
                String id=rs.getString("unit_id");
                units.stream().filter(u->u.id().equals(id)).findFirst().ifPresent(u->{
                    try {
                        if(u.revision().equals(rs.getString("revision"))) latest.put(id,new Attempt(
                            rs.getInt("choice"),rs.getBoolean("is_correct"),rs.getLong("attempts"),u.explanation()));
                    } catch(java.sql.SQLException e){throw new IllegalStateException(e);}
                });
            });
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(units.stream().map(u->u.view(marked.contains(u.id()),latest.get(u.id()))).toList());
    }
    @PutMapping("/{id}/read")
    public ResponseEntity<Void> read(@PathVariable String id){
        find(id);jdbc.update("MERGE INTO spring_course_reading(unit_id) KEY(unit_id) VALUES (?)",id);
        return ResponseEntity.noContent().build();
    }
    @PostMapping("/{id}/answer")
    public ResponseEntity<Attempt> answer(@PathVariable String id,@Valid @RequestBody Answer request){
        Unit u=find(id);
        if(!u.revision().equals(request.revision()))throw new ResponseStatusException(CONFLICT,"학습 자료 버전이 변경됐습니다.");
        boolean correct=u.correct()==request.choice();
        jdbc.update("INSERT INTO spring_course_attempts(unit_id,revision,choice,is_correct) VALUES(?,?,?,?)",id,u.revision(),request.choice(),correct);
        long count=jdbc.queryForObject("SELECT COUNT(*) FROM spring_course_attempts WHERE unit_id=? AND revision=?",Long.class,id,u.revision());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new Attempt(request.choice(),correct,count,u.explanation()));
    }
    private Unit find(String id){return units.stream().filter(u->u.id().equals(id)).findFirst()
            .orElseThrow(()->new ResponseStatusException(NOT_FOUND));}
    public record Answer(@NotNull @Min(0) @Max(2) Integer choice,@NotBlank @Size(max=80) String revision){}
    public record Attempt(int choice,boolean correct,long attempts,String explanation){}
    public record View(String id,String title,String whyLearn,String whyUse,String mechanism,String code,String application,
                       String aiEra,String pitfall,String prompt,List<String> options,String exercise,String verify,
                       String sourceUrl,String revision,boolean read,Attempt latest){}
    private record Unit(String id,String title,String whyLearn,String whyUse,String mechanism,String code,String application,
                        String aiEra,String pitfall,String prompt,List<String> options,int correct,String explanation,String exercise,
                        String verify,String sourceUrl,String revision){
        View view(boolean read,Attempt latest){return new View(id,title,whyLearn,whyUse,mechanism,code,application,aiEra,pitfall,prompt,options,exercise,verify,sourceUrl,revision,read,latest);}
    }
}
