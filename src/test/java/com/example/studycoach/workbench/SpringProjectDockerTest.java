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
