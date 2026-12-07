package com.example.studycoach.workbench;

import com.fasterxml.jackson.databind.*;
import java.io.IOException;
import java.util.*;

/** Structural grounding only. A matching quotation does not establish semantic correctness. */
final class ExpertReviewAudit {
 private static final Set<String> VERDICTS=Set.of("SUPPORTED_BY_SUMMARY","CONTRADICTED","UNCERTAIN");
 private ExpertReviewAudit(){}
 static String excerpt(String text){return text.substring(0,Math.min(1200,text.length()));}
 static List<Finding> parse(ObjectMapper mapper,String raw,List<ExpertCouncilController.Stage> opinions,List<GroundedLearningSearch.Card> sources)throws IOException{
  var root=mapper.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(raw);
  if(root==null||!root.isObject()||root.size()!=4)throw invalid();
  var list=root.path("findings");
  if(!list.isArray()||list.size()!=opinions.size()||opinions.isEmpty()||opinions.size()>3)throw invalid();
  var roles=new LinkedHashSet<String>();
  var result=new ArrayList<Finding>();
  for(var finding:list){
   if(!finding.isObject()||finding.size()!=6)throw invalid();
   String role=field(finding,"role",40),quote=field(finding,"quote",180),sourceId=field(finding,"sourceId",80),
     evidence=field(finding,"evidenceQuote",180),verdict=field(finding,"verdict",40),reason=field(finding,"reason",240);
   if(!VERDICTS.contains(verdict)||!roles.add(role))throw invalid();
   var stage=opinions.stream().filter(s->s.role().equals(role)).findFirst().orElseThrow(ExpertReviewAudit::invalid);
   if(!excerpt(stage.explanation()).contains(quote)||!stage.sourceIds().contains(sourceId))throw invalid();
   var card=sources.stream().filter(c->c.id().equals(sourceId)).findFirst().orElseThrow(ExpertReviewAudit::invalid);
   if(!card.evidence().contains(evidence))throw invalid();
   result.add(new Finding(role,quote,sourceId,evidence,verdict,reason));
  }
  return List.copyOf(result);
 }
 private static String field(JsonNode n,String k,int max)throws IOException{
  var v=n.path(k);if(!v.isTextual()||v.asText().isBlank()||v.asText().length()>max)throw invalid();return v.asText();
 }
 private static IOException invalid(){return new IOException("invalid structured review");}
 record Finding(String role,String quote,String sourceId,String evidenceQuote,String verdict,String reason){}
}
