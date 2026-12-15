import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;

// Runs only inside the disposable judge. No test output or exception message leaves it.
class Inspect {
    public static void main(String[] args) throws Exception {
        var factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        String suite = "com.example.reservation." + args[0];
        var file = Path.of("target/surefire-reports/TEST-" + suite + ".xml");
        var cases = factory.newDocumentBuilder().parse(file.toFile()).getElementsByTagName("testcase");
        if (cases.getLength() < 1 || cases.getLength() > 10) throw new IllegalArgumentException();
        var names = new HashSet<String>();
        var at = Pattern.compile("[(]" + args[1] + "[.]java:([1-9][0-9]{0,3})[)]");
        for (int i=0; i<cases.getLength(); i++) {
            Element test = (Element) cases.item(i);
            String name = test.getAttribute("name");
            if (!suite.equals(test.getAttribute("classname")) || !name.matches("[a-zA-Z][a-zA-Z0-9]{0,99}")
                    || !names.add(name) || test.getElementsByTagName("skipped").getLength()!=0)
                throw new IllegalArgumentException();
            String status = "PASS", line = "0";
            for (String kind : List.of("failure","error")) {
                var issue = (Element) test.getElementsByTagName(kind).item(0);
                if (issue == null) continue;
                status = kind.equals("failure") ? "FAIL" : "ERROR";
                var match = at.matcher(issue.getTextContent());
                if (match.find()) line = match.group(1);
            }
            System.out.println(name+"|"+status+"|"+line);
        }
    }
}
