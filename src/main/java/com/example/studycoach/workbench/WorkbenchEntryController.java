package com.example.studycoach.workbench;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
@Controller
public class WorkbenchEntryController {
 @GetMapping({"/","/learn"}) public String home(){return "redirect:/learn/";}
 // Spring Boot only maps the root welcome page automatically. Explicitly serve this nested SPA entry.
 @GetMapping("/learn/") public String workbench(){return "forward:/learn/index.html";}
}
