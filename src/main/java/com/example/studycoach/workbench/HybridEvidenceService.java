package com.example.studycoach.workbench;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
@Service
public class HybridEvidenceService {
 private final GroundedLearningSearch lexical;
 private final LocalEmbeddingClient embeddings;
 public HybridEvidenceService(GroundedLearningSearch lexical,LocalEmbeddingClient embeddings){this.lexical=lexical;this.embeddings=embeddings;}
 public boolean enabled(){return embeddings.enabled();}
 public Result search(String domain,String question){
  var base=lexical.search(domain,question);
  if(base.status().equals("OUT_OF_SCOPE"))return new Result("OUT_OF_SCOPE","NONE",List.of(),base.notice());
  var candidates=lexical.domainCards(domain);
  var inputs=new ArrayList<String>();inputs.add(question);
  for(var c:candidates)inputs.add(c.title()+"\n"+c.evidence()+"\n"+String.join(", ",c.aliases()));
  List<double[]> vs;
  try{vs=embeddings.vectors(inputs);}
  catch(ResponseStatusException ex){
   return new Result(base.status().equals("MATCH")?"MATCH":"NO_MATCH","LEXICAL_FALLBACK",base.sources().stream().map(c->new Match(c,null,true)).toList(),"임베딩 사용 불가. 기존 키워드 결과만 표시합니다.");
  }
  var ids=base.sources().stream().map(GroundedLearningSearch.Card::id).toList();
  var matches=new ArrayList<Match>();
  for(int i=0;i<candidates.size();i++){
   var c=candidates.get(i);double similarity=cosine(vs.getFirst(),vs.get(i+1));
   boolean keyword=ids.contains(c.id());
   if(keyword||similarity>=.62)matches.add(new Match(c,Math.round(similarity*1000)/1000.0,keyword));
  }
  matches.sort(Comparator.<Match>comparingDouble(m->(m.similarity()==null?0:m.similarity())+(m.keyword()?.20:0)).reversed().thenComparing(m->m.card().id()));
  var top=matches.stream().limit(3).toList();
  return new Result(top.isEmpty()?"NO_MATCH":"CANDIDATES","HYBRID",top,top.isEmpty()?"관련 후보를 찾지 못했습니다.":"혼합 순위입니다. 임시 임계값 0.62는 정확성/확률이 아니며 실제 질문 평가가 필요합니다. 후보는 근거의 충분성을 보장하지 않습니다.");
 }
 static double cosine(double[] a,double[] b){
  if(a.length!=b.length||a.length==0)throw new IllegalArgumentException("embedding width mismatch");
  double dot=0,na=0,nb=0;for(int i=0;i<a.length;i++){dot+=a[i]*b[i];na+=a[i]*a[i];nb+=b[i]*b[i];}
  if(!Double.isFinite(dot)||na<=0||nb<=0||!Double.isFinite(na)||!Double.isFinite(nb))throw new IllegalArgumentException("invalid embedding");
  return dot/Math.sqrt(na*nb);
 }
 public record Match(GroundedLearningSearch.Card card,Double similarity,boolean keyword){}
 public record Result(String status,String method,List<Match> matches,String notice){}
}
