package com.example.studycoach.workbench;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
@EnabledIfEnvironmentVariable(named="SPRING_PROJECT_SMOKE",matches="true")
class SpringProjectDockerTest{
 private final SpringProjectRunner runner=new SpringProjectRunner(true);
 @Test void learnerJUnitAndLockerControllerInIsolatedContainers(){
  var lab=new LockerLab(runner);
  String suite="""
package com.example.reservation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LockerTest {
  @Test void checks() {
    Locker l=new Locker();
    assertTrue(l.put("A"));
    assertFalse(l.put("A"));
    assertFalse(l.take("B"));
  }
}
""";
  var report=lab.run(new LockerLab.Request(LockerLab.Mode.JUNIT,suite));
  assertEquals("COMPLETE",report.status());
  assertEquals(List.of("PASS","FAIL","FAIL","PASS"),report.stages().stream().map(LockerLab.Stage::status).toList());
  assertEquals(8,report.stages().get(1).line());
  // The return-value checks alone miss damage to another parcel.
  assertEquals("collateral",report.stages().get(3).id());
  String withState=suite.replace("    assertFalse(l.take(\"B\"));", """
    assertFalse(l.take("B"));
    assertTrue(l.put("B"));
    assertTrue(l.take("A"));
    assertEquals(1,l.size());
    assertTrue(l.take("B"));
""");
  var stronger=lab.run(new LockerLab.Request(LockerLab.Mode.JUNIT,withState));
  assertEquals("COMPLETE",stronger.status());
  assertEquals(List.of("PASS","FAIL","FAIL","FAIL"),stronger.stages().stream().map(LockerLab.Stage::status).toList());
  assertEquals(12,stronger.stages().get(3).line());
  var broken=lab.run(new LockerLab.Request(LockerLab.Mode.JUNIT,"bad code"));
  assertEquals("BUILD_ERROR",broken.status());
  assertEquals(1,broken.line());
  String controller="""
package com.example.reservation;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
@RestController
public class LockerController {
 private final java.util.Set<String> ids = new java.util.HashSet<>();
 @PutMapping("/lockers/{id}") ResponseEntity<Void> add(@PathVariable("id") String id){
   return ResponseEntity.status(ids.add(id)?201:409).build();
 }
 @DeleteMapping("/lockers/{id}") ResponseEntity<Void> take(@PathVariable("id") String id){
   return ResponseEntity.status(ids.remove(id)?204:404).build();
 }
 @GetMapping("/lockers/count") int count(){return ids.size();}
}
""";
  var api=lab.run(new LockerLab.Request(LockerLab.Mode.API,controller));
  assertEquals("COMPLETE",api.status());
  assertEquals(5,api.stages().size());
  for(var check:api.stages())assertEquals("PASS",check.status(),check.id());
 }
 @Test void allReferenceProjectsOnBothEngines()throws Exception{
  for(String id:List.of("reservation-api","coupon-claim","seat-cancellation","bundle-reservation")){
   var files=new LinkedHashMap<String,String>();String dir=id.equals("reservation-api")?"src/main/java/com/example/reservation":"variants/"+id;
   for(String name:SpringProjectRunner.FILES)files.put(name,Files.readString(Path.of("labs/spring-implementation",dir,name)));
   for(var engine:SpringProjectRunner.Engine.values()){
    var result=runner.run(id,engine,SpringProjectRunner.Mode.FULL,files);assertEquals("PASS",result.status(),id+" "+engine+" "+result.feedback()+" "+result.cases());assertEquals(id.equals("coupon-claim")?8:id.equals("bundle-reservation")?12:10,result.passed());assertEquals(result.total(),result.cases().size());
   }
  }
 }
 @Test void actualReferenceStarterAndCompilerAreDistinguished()throws Exception{
  var files=new LinkedHashMap<String,String>();
  for(String name:SpringProjectRunner.FILES)files.put(name,Files.readString(Path.of("labs/spring-implementation/src/main/java/com/example/reservation",name)));
  var full=runner.run(SpringProjectRunner.Mode.FULL,files);assertEquals("PASS",full.status(),full.feedback());assertEquals(10,full.passed());
  // Replace a correct service with the explicit unfinished starter. Real contracts must fail.
  var json=new ObjectMapper().readTree(Files.readString(Path.of("src/main/resources/spring-project/challenge.json")));
  for(var f:json.path("files"))if(f.path("name").asText().equals("ReservationService.java"))files.put("ReservationService.java",f.path("code").asText());
  var fail=runner.run(SpringProjectRunner.Mode.PUBLIC,files);assertEquals("FAIL",fail.status(),fail.feedback());assertTrue(fail.passed()<4);
  files.put("ReservationService.java","this is not java");
  var build=runner.run(SpringProjectRunner.Mode.PUBLIC,files);assertEquals("BUILD_ERROR",build.status(),build.feedback());assertEquals(0,build.total());
  files.put("ReservationService.java","package com.example.reservation;\nclass ReservationService {\n    int missing = ;\n}");
  var exam=runner.run("seat-cancellation",SpringProjectRunner.Engine.H2,SpringProjectRunner.Mode.FULL,files);
  assertEquals("BUILD_ERROR",exam.status());
  assertEquals(new SpringProjectRunner.Location("ReservationService.java",3,19),exam.location());
 }
}
