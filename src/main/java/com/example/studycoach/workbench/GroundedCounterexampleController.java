package com.example.studycoach.workbench;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.util.*;
import static org.springframework.http.HttpStatus.*;

/** Editorial, fixed cases. No model call, automatic mastery update or arbitrary claim grading. */
@RestController
@RequestMapping("/api/workbench/grounded/counterexamples")
public class GroundedCounterexampleController {
 static final Set<String> LABELS=Set.of("SUPPORTED_BY_SUMMARY","CONTRADICTED","UNCERTAIN");
 private final List<Case> cases;
 private final GroundedLearningSearch search;
 public GroundedCounterexampleController(ObjectMapper mapper,GroundedLearningSearch search)throws IOException{
  this.search=search;
  try(var in=new ClassPathResource("grounded-learning/counterexamples.json").getInputStream()){
   cases=List.copyOf(mapper.readValue(in,new TypeReference<List<Case>>(){}));
  }
  if(cases.isEmpty()||cases.stream().map(Case::id).distinct().count()!=cases.size())throw new IllegalStateException("invalid counterexample IDs");
  for(var c:cases){
   var card=search.card(c.sourceId()).orElseThrow();
   if(!card.domain().equals(c.domain())||!LABELS.contains(c.expected())||c.claim().isBlank()||c.reason().isBlank())throw new IllegalStateException("invalid counterexample");
  }
 }
 @GetMapping public ResponseEntity<List<Question>> questions(@RequestParam String domain){
  if(!Set.of("JAVA","SPRING","MYSQL","H2").contains(domain))throw new ResponseStatusException(BAD_REQUEST);
  var selected=new ArrayList<>(cases.stream().filter(c->c.domain().equals(domain)).toList());
  Collections.shuffle(selected);
  return noStore(selected.stream().map(c->{
   var card=search.card(c.sourceId()).orElseThrow();
   return new Question(c.id(),c.sourceId(),card.title(),c.claim(),card.evidence());
  }).toList());
 }
 @PostMapping("/grade") public ResponseEntity<Grade> grade(@Valid @RequestBody Submission submission){
  if(!LABELS.contains(submission.verdict()))throw new ResponseStatusException(BAD_REQUEST);
  var c=cases.stream().filter(x->x.id().equals(submission.id())).findFirst().orElseThrow(()->new ResponseStatusException(NOT_FOUND));
  var card=search.card(c.sourceId()).orElseThrow();
  return noStore(new Grade(c.id(),c.expected().equals(submission.verdict()),c.expected(),c.reason(),card.url(),card.practice()));
 }
 private static <T> ResponseEntity<T> noStore(T value){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(value);}
 record Case(String id,String sourceId,String domain,String question,String claim,String expected,String reason){}
 public record Question(String id,String sourceId,String title,String claim,String evidence){}
 public record Submission(@NotBlank @Size(max=40) String id,@NotBlank @Size(max=40) String verdict){}
 public record Grade(String id,boolean correct,String expected,String reason,String sourceUrl,String practice){}
}
