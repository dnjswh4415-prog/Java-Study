package com.example.studycoach.workbench;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController
@RequestMapping("/api/workbench/mysql-playground")
public class MysqlPlaygroundController {
 private final MysqlPlayground playground;
 public MysqlPlaygroundController(MysqlPlayground playground){this.playground=playground;}
 @GetMapping("/status") public ResponseEntity<Map<String,Boolean>> status(){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("enabled",playground.enabled()));}
 @PostMapping("/run") public ResponseEntity<MysqlPlayground.Result> run(@Valid @RequestBody Request request){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(playground.run(request.sql()));}
 public record Request(@NotBlank @Size(max=16000) String sql,@NotNull @AssertTrue Boolean consentToDisposableExecution){}
}
