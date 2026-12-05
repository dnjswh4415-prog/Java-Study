package com.example.studycoach.workbench;
import com.example.studycoach.ai.OllamaClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.springframework.http.HttpStatus.*;
@RestController
@RequestMapping("/api/workbench/mysql-course/coach")
public class MysqlCoachController {
 private final MysqlCourseController catalog;
 private final OllamaClient model;
 private final ObjectMapper mapper;
 private final MysqlCourseEngine engine;
 public MysqlCoachController(MysqlCourseController catalog,OllamaClient model,ObjectMapper mapper,MysqlCourseEngine engine){this.catalog=catalog;this.model=model;this.mapper=mapper;this.engine=engine;}
 private boolean ready(){return model.ready()&&model.model()!=null&&!model.model().toLowerCase(Locale.ROOT).matches(".*(?:-cloud|:cloud)(?::.*)?$");}
 @GetMapping("/status") public ResponseEntity<Map<String,Boolean>> status(){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("enabled",ready()));}
 @PostMapping("/review") public ResponseEntity<Reply> review(@Valid @RequestBody Request req)throws IOException{
  var unit=catalog.find(req.unitId());
  if(!unit.revision().equals(req.revision()))throw new ResponseStatusException(CONFLICT);
  if(req.sql().getBytes(StandardCharsets.UTF_8).length>5000)throw new ResponseStatusException(BAD_REQUEST);
  if(!ready())throw new ResponseStatusException(SERVICE_UNAVAILABLE);
  var input=new LinkedHashMap<String,Object>();
  input.put("engine","MySQL 8.4 InnoDB; not H2");
  input.put("unit",unit.title());input.put("principle",unit.mechanism());input.put("exercise",unit.exercise());
  input.put("publicSchema",MysqlMutationEngine.supports(unit.id())?"stock(id,quantity), reservations(id,product_id,quantity); dedicated resettable schema":"products(id,name,stock), orders(id,product_id,quantity,status); public SELECT fixture only");
  input.put("learnerSql",req.sql());input.put("question",req.question()==null?"":req.question());input.put("mode",req.mode());
  MysqlCourseEngine.Plan plan=Boolean.TRUE.equals(req.includeExplain())?engine.explain(req.sql()):null;
  input.put("serverObservation",plan==null?"없음. SQL 및 질문의 정적 검토만. 실행·EXPLAIN·성능 측정·잠금 실험을 하지 않음.":plan);
  String system=WorkbenchCodeCoachController.SYSTEM.replace("Java 21 / H2 SQL","MySQL 8.4 InnoDB SQL")
      +"\n일반 EXPLAIN 관찰이 제공되면 실제 서버에서 받은 공개 데이터 실행 계획만 해석한다. EXPLAIN은 추정 계획이며 SELECT 실행 시간이나 EXPLAIN ANALYZE가 아니다. 관찰이 없으면 정적 검토만 한다. 존재하지 않는 인덱스 선택이나 성능 수치를 지어내지 않는다. 변경 SQL 문법 제한과 DB 문법 오류를 혼동하지 않는다. 질문에 적힌 오류는 사용자 보고이며 실제 서버 관찰이 아니다. 인덱스와 격리 수준의 조건을 설명하고 작은 반례/실제 테스트를 제안한다.";
  var answer=WorkbenchCodeCoachController.parse(mapper,model.explainCourse(system,mapper.writeValueAsString(input)));
  return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new Reply(model.model(),unit.sourceUrl(),answer,plan));
 }
 public record Request(@NotBlank @Size(max=80) String unitId,@NotBlank @Size(max=80) String revision,
   @NotBlank @Size(max=5000) String sql,@Pattern(regexp="hint|review") @NotBlank String mode,@Size(max=400) String question,
   @NotNull @AssertTrue Boolean consentToLocalAI,Boolean includeExplain){}
 public record Reply(String model,String sourceUrl,WorkbenchCodeCoachController.Answer answer,MysqlCourseEngine.Plan plan){}
}
