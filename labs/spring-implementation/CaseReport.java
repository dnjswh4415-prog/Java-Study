import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import java.nio.file.Path;
import java.util.*;
public class CaseReport {
 public static void main(String[] args)throws Exception{
  var factory=DocumentBuilderFactory.newInstance();
  factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);
  factory.setAttribute(javax.xml.XMLConstants.ACCESS_EXTERNAL_DTD,"");
  factory.setAttribute(javax.xml.XMLConstants.ACCESS_EXTERNAL_SCHEMA,"");
  var names=new HashSet<String>();
  for(String suite:args[0].split(",")){
   var doc=factory.newDocumentBuilder().parse(Path.of("target/surefire-reports/TEST-com.example.reservation."+suite+".xml").toFile());
   var cases=doc.getElementsByTagName("testcase");
   for(int i=0;i<cases.getLength();i++){
    var c=(Element)cases.item(i);String n=c.getAttribute("name");
    if(!n.matches("[A-Za-z][A-Za-z0-9]{0,100}")||!names.add(n)||c.getElementsByTagName("skipped").getLength()!=0)throw new IllegalStateException();
    String status=c.getElementsByTagName("error").getLength()>0?"ERROR":c.getElementsByTagName("failure").getLength()>0?"FAIL":"PASS";
    System.out.println("CASE|"+n+"|"+status);
   }
  }
 }
}
