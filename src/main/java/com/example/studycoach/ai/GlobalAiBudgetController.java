package com.example.studycoach.ai;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController
@RequestMapping("/api/workbench/ai-budget")
public class GlobalAiBudgetController{
 private final GlobalAiBudget budget;public GlobalAiBudgetController(GlobalAiBudget budget){this.budget=budget;}
 @GetMapping public List<GlobalAiBudget.Pool> status(){return budget.status();}
}
