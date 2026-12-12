import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import java.nio.file.Path;
import java.util.*;
public class JudgeReport {
 public static void main(String[] args){
  try {
   var factory=DocumentBuilderFactory.newInstance();
   factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);
   factory.setAttribute(javax.xml.XMLConstants.ACCESS_EXTERNAL_DTD,"");
   factory.setAttribute(javax.xml.XMLConstants.ACCESS_EXTERNAL_SCHEMA,"");
   var lines=new ArrayList<String>();var names=new HashSet<String>();int passed=0;
   for(String suite:args[0].split(",")){
    var root=factory.newDocumentBuilder().parse(Path.of("target/surefire-reports/TEST-com.example.evolution."+suite+".xml").toFile()).getDocumentElement();
    var cases=root.getElementsByTagName("testcase");int expected=switch(suite){case "ProductV1ContractTest"->5;case "MemberV2ContractTest"->6;case "AuthV3ContractTest"->7;case "OrderV4ContractTest"->8;case "ConcurrencyV5ContractTest"->8;default->throw new IllegalArgumentException();};
    if(cases.getLength()!=expected||Integer.parseInt(root.getAttribute("tests"))!=expected||Integer.parseInt(root.getAttribute("skipped"))!=0)throw new IllegalStateException();
    for(int i=0;i<cases.getLength();i++){
     var c=(Element)cases.item(i);String id=c.getAttribute("name");
     if(!id.matches("[A-Za-z][A-Za-z0-9]{0,100}")||!names.add(id)||c.getElementsByTagName("skipped").getLength()!=0)throw new IllegalStateException();
     String status=c.getElementsByTagName("error").getLength()>0?"ERROR":c.getElementsByTagName("failure").getLength()>0?"FAIL":"PASS";
     if(status.equals("PASS"))passed++;
     lines.add("CASE|"+id+"|"+status);
    }
   }
   int total=Integer.parseInt(args[1]),rc=Integer.parseInt(args[2]);
   if(lines.size()!=total||(rc==0)!=(passed==total))throw new IllegalStateException();
   System.out.println("RESULT|"+(passed==total?"PASS":"FAIL")+"|"+passed+"|"+total);
   lines.forEach(System.out::println);
  }catch(Exception ex){System.out.println("RESULT|EXECUTION_ERROR|0|0");}
 }
}
