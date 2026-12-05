package com.example.studycoach.workbench;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import static org.springframework.http.HttpStatus.*;
@RestController
@RequestMapping("/api/workbench/personal-relations")
public class PersonalRelationsController{
 private final AdaptivePathService paths;private final DiscoveredRelationsController discovered;
 public PersonalRelationsController(AdaptivePathService paths,DiscoveredRelationsController discovered){this.paths=paths;this.discovered=discovered;}
 @GetMapping public List<AdaptivePathService.Personal> list(){return paths.personal();}
 @PostMapping public List<AdaptivePathService.Personal> adopt(@Valid @RequestBody Request r){
  if(discovered.candidates().stream().noneMatch(c->c.a().equals(r.target())&&c.b().equals(r.prerequisite())||c.b().equals(r.target())&&c.a().equals(r.prerequisite())))throw new ResponseStatusException(CONFLICT,"현재 공동 실패 후보에서만 선택할 수 있습니다.");
  paths.adopt(r.target(),r.prerequisite(),r.reason());return paths.personal();
 }
 @DeleteMapping("/{target}/{prerequisite}") public List<AdaptivePathService.Personal> delete(@PathVariable String target,@PathVariable String prerequisite){paths.removePersonal(target,prerequisite);return paths.personal();}
 public record Request(@NotBlank @Size(max=80) String target,@NotBlank @Size(max=80) String prerequisite,@NotBlank @Size(min=10,max=500) String reason,@NotNull @AssertTrue Boolean verifiedByLearner){}
}
