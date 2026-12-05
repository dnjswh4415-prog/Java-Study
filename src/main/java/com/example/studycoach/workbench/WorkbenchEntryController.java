package com.example.studycoach.workbench;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
@Controller
public class WorkbenchEntryController {
 @GetMapping({"/","/learn"}) public String home(){return "redirect:/learn/";}
}
