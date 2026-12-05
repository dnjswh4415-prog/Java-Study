package com.example.studycoach.workbench;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.util.*;
import static org.springframework.http.HttpStatus.*;
@Service
public class AdaptivePathService {
 private final Map<String,Node> graph;
 private final LearningInsightsService insights;
 private final GroundedLearningSearch evidence;
 private final RetentionService retention;
 public AdaptivePathService(ObjectMapper mapper,LearningInsightsService insights,GroundedLearningSearch evidence,RetentionService retention)throws IOException{
  this.insights=insights;this.evidence=evidence;this.retention=retention;
  try(var in=new ClassPathResource("learning-graph/nodes.json").getInputStream()){
   var list=mapper.readValue(in,new TypeReference<List<Node>>(){});
   var m=new LinkedHashMap<String,Node>();for(var n:list)if(m.put(n.id(),n)!=null)throw new IllegalStateException("duplicate graph node");
   graph=Collections.unmodifiableMap(m);
  }
  validate(graph);
  validateCoverage(mapper,graph);
  for(var n:graph.values())for(var id:n.evidenceIds()){
   var c=evidence.card(id).orElseThrow(()->new IllegalStateException("missing evidence "+id));
   if(!c.domain().equals(n.domain()))throw new IllegalStateException("mismatched evidence domain");
  }
 }
 static void validateCoverage(ObjectMapper mapper,Map<String,Node> graph)throws IOException{
  var expected=new HashSet<String>();
  try(var in=new ClassPathResource("workbench/catalog.json").getInputStream()){
   for(var n:mapper.readTree(in).path("lessons"))expected.add(n.path("id").asText());
  }
  for(String course:List.of("spring","mysql")){
   try(var in=new ClassPathResource(course+"-course/catalog.json").getInputStream()){
    for(var n:mapper.readTree(in))expected.add((course.equals("spring")?"s-":"m-")+n.path("id").asText());
   }
  }
  if(!expected.equals(graph.keySet()))throw new IllegalStateException("learning graph coverage differs from active courses");
 }
 static void validate(Map<String,Node> graph){
  for(var n:graph.values()){
   var seen=new HashSet<String>();
   for(var p:n.prerequisites())if(!graph.containsKey(p.id())||!seen.add(p.id())||p.reason().isBlank())throw new IllegalStateException("invalid prerequisite "+p.id());
  }
  var done=new HashSet<String>();var visiting=new HashSet<String>();
  for(String id:graph.keySet())visit(id,graph,done,visiting);
 }
 private static void visit(String id,Map<String,Node> g,Set<String> done,Set<String> visiting){
  if(done.contains(id))return;if(!visiting.add(id))throw new IllegalStateException("cycle "+id);
  for(var p:g.get(id).prerequisites())visit(p.id(),g,done,visiting);
  visiting.remove(id);done.add(id);
 }
 private Map<String,LearningInsightsService.Concept> records(LearningInsightsService.Dashboard dashboard){
  var m=new HashMap<String,LearningInsightsService.Concept>();for(var c:dashboard.concepts())m.put(c.key(),c);return m;
 }
 public Catalog catalog(){
  var dashboard=insights.dashboard();var records=records(dashboard);
  var entries=graph.values().stream().map(n->{var c=records.get(n.insightKey());return new Target(n.id(),n.domain(),n.title(),c==null?"UNOBSERVED":c.status(),c==null?3:c.priority());}).toList();
  var recommended=entries.stream().filter(t->t.priority()<4).sorted(Comparator.comparingInt(Target::priority).thenComparing(Target::domain).thenComparing(Target::id)).limit(5).toList();
  return new Catalog(dashboard.asOf(),entries,recommended,graph.values().stream().mapToInt(n->n.prerequisites().size()).sum());
 }
 public Plan plan(String target,int depth,boolean skipConfirmed){
  if(!graph.containsKey(target))throw new ResponseStatusException(NOT_FOUND,"학습 단원 없음");
  if(depth<1||depth>6)throw new ResponseStatusException(BAD_REQUEST,"탐색 깊이 1~6");
  var dashboard=insights.dashboard();var records=records(dashboard);
  var schedules=retention.schedules();var lapses=new HashMap<String,Integer>();
  for(var c:retention.cards()){var s=schedules.get(c.id());if(s!=null)lapses.merge(c.nodeId(),s.lapses(),Integer::sum);}
  var distances=new LinkedHashMap<String,Integer>();var queue=new ArrayDeque<String>();distances.put(target,0);queue.add(target);
  var boundary=new LinkedHashSet<String>();
  while(!queue.isEmpty()){
   var id=queue.removeFirst();int d=distances.get(id);
   for(var p:graph.get(id).prerequisites()){
    if(distances.containsKey(p.id()))continue;
    if(d>=depth){boundary.add(p.id());continue;}
    distances.put(p.id(),d+1);queue.addLast(p.id());
   }
  }
  boundary.removeAll(distances.keySet());
  var remaining=new LinkedHashSet<>(distances.keySet());var ordered=new ArrayList<Step>();var skipped=new ArrayList<Step>();
  // BFS discovers shortest distance. Topological ordering of the discovered subgraph puts prerequisites first.
  while(!remaining.isEmpty()){
   String id=remaining.stream().filter(x->graph.get(x).prerequisites().stream().noneMatch(p->remaining.contains(p.id())))
     .min(Comparator.<String>comparingInt(x->{var c=records.get(graph.get(x).insightKey());return c==null?3:c.priority();})
       .thenComparing(Comparator.comparingInt((String x)->lapses.getOrDefault(x,0)).reversed())
       .thenComparing(Comparator.comparingInt((String x)->distances.get(x)).reversed()).thenComparing(x->x)).orElseThrow();
   remaining.remove(id);
   var n=graph.get(id);var c=records.get(n.insightKey());String status=c==null?"UNOBSERVED":c.status();
   boolean skip=!id.equals(target)&&skipConfirmed&&status.equals("MULTIPLE_MODES");
   var links=n.prerequisites().stream().filter(p->distances.containsKey(p.id())).toList();
   var requiredBy=distances.keySet().stream().filter(other->graph.get(other).prerequisites().stream().anyMatch(p->p.id().equals(id))).map(other->new RequiredBy(other,graph.get(other).title(),graph.get(other).prerequisites().stream().filter(p->p.id().equals(id)).findFirst().orElseThrow().reason(),1+Math.min(5,lapses.getOrDefault(id,0)))).toList();
   var next=c==null?new LearningInsightsService.Next("개념부터 학습",n.href(),"현재 평가 기록 없음"):c.next();
   var cards=n.evidenceIds().stream().map(x->evidence.card(x).orElseThrow()).toList();
   var step=new Step(n.id(),n.domain(),n.title(),distances.get(id),status,n.why(),n.application(),n.aiEra(),n.href(),next,links,requiredBy,c==null?List.of():c.modes(),cards,n.sourceUrl());
   if(skip)skipped.add(step);else ordered.add(step);
  }
  return new Plan(dashboard.asOf(),target,depth,distances.size(),ordered,skipped,boundary.stream().map(id->new Boundary(id,graph.get(id).title())).toList());
 }
 public record Edge(String id,String reason){}
 public record Node(String id,String domain,String title,String insightKey,String href,String why,String application,String aiEra,String sourceUrl,List<Edge> prerequisites,List<String> evidenceIds){}
 public record Target(String id,String domain,String title,String status,int priority){}
 public record Catalog(String asOf,List<Target> targets,List<Target> recommended,int edgeCount){}
 public record RequiredBy(String id,String title,String reason,int reviewWeight){}
 public record Boundary(String id,String title){}
 public record Step(String id,String domain,String title,int distance,String status,String why,String application,String aiEra,String href,LearningInsightsService.Next next,List<Edge> prerequisites,List<RequiredBy> requiredBy,List<LearningInsightsService.Mode> modes,List<GroundedLearningSearch.Card> sources,String sourceUrl){}
 public record Plan(String asOf,String target,int depth,int discovered,List<Step> steps,List<Step> skipped,List<Boundary> beyondDepth){}
}
