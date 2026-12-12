package com.example.studycoach.workbench;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
@EnabledIfEnvironmentVariable(named="EVOLUTION_DOCKER_SMOKE",matches="true")
class CommerceEvolutionDockerTest{
 @Test void cumulativeReferenceRunsBothEnginesAndBrokenCodeFails()throws Exception{
  var runner=new CommerceEvolutionRunner(true);
  Path root=Path.of("labs/commerce-evolution");
  var reference=new TreeMap<String,String>();
  try(var stream=Files.list(root.resolve("src/main/java/com/example/evolution"))){
   for(var file:stream.filter(p->p.toString().endsWith(".java")).toList())reference.put(file.getFileName().toString(),Files.readString(file));
  }
  for(int stage=1;stage<=5;stage++){
   var sources=new TreeMap<>(reference);
   if(stage==1)sources.put("MemberService.java",Files.readString(root.resolve("starter/MemberService.java")));
   if(stage<3)for(String name:List.of("AuthService.java","SecurityConfig.java"))sources.put(name,Files.readString(root.resolve("starter").resolve(name)));
   if(stage<4)for(String name:List.of("Inventory.java","InventoryRepository.java","PurchaseOrder.java","PurchaseLine.java","PurchaseOrderRepository.java","OrderController.java","OrderService.java"))sources.remove(name);
   for(String engine:List.of("H2","MYSQL")){
    var result=runner.run(stage,engine,sources);
    assertEquals("PASS",result.status(),"V"+stage+" "+engine+" "+result);
    assertEquals(CommerceEvolutionRunner.total(stage),result.passed());
   }
  }
  var ignoresKey=new TreeMap<>(reference);
  String controller=ignoresKey.get("OrderController.java");
  String mutant=controller.replace("key==null?service.create(auth.getName(),request.items()):service.create(auth.getName(),request.items(),key)","service.create(auth.getName(),request.items())");
  assertNotEquals(controller,mutant);ignoresKey.put("OrderController.java",mutant);
  var bad=runner.run(5,"H2",ignoresKey);
  assertEquals("FAIL",bad.status(),bad.toString());
  assertTrue(bad.cases().stream().anyMatch(c->c.id().equals("sameKeyConcurrentRequestsCreateExactlyOneOrder")&&!c.status().equals("PASS")));
  assertTrue(bad.cases().stream().filter(c->CommerceEvolutionRunner.cases(4).contains(c.id())).allMatch(c->c.status().equals("PASS")));
  var broken=new TreeMap<>(reference);broken.put("ProductService.java",Files.readString(root.resolve("starter/ProductService.java")));
  var fail=runner.run(4,"H2",broken);assertEquals("FAIL",fail.status(),fail.toString());assertTrue(fail.passed()<26);
  broken.put("ProductService.java","not java");
  assertEquals("BUILD_ERROR",runner.run(3,"H2",broken).status());
 }
}
