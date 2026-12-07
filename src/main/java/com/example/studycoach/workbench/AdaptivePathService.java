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
 @org.springframework.beans.factory.annotation.Autowired private org.springframework.jdbc.core.JdbcTemplate personalDb;
 private final Object personalLock=new Object();
 private static final List<OptionalEdge> OPTIONAL=List.of(
  new OptionalEdge("s-ioc","advanced-strategy","구현 교체가 어려울 때 전략 객체 주입을 추가로 검증합니다."),
  new OptionalEdge("s-jpa","m-join","관계 조회가 어려울 때 실제 조인 행을 확인합니다."),
  new OptionalEdge("s-transaction","m-locking","트랜잭션 설명에서 반복 어려움이 있으면 잠금 실패 범위를 추가 확인합니다."),
  new OptionalEdge("s-performance","advanced-virtual","조회 병목과 스레드 자원 제한을 비교합니다."),
  new OptionalEdge("advanced-stream","list-filter","연산 순서가 어려울 때 작은 목록 필터부터 확인합니다."),
  new OptionalEdge("m-index","m-aggregate","집계 쿼리의 실행 계획을 추가 확인합니다."));
 private record OptionalEdge(String target,String prerequisite,String reason){}
 public AdaptivePathService(ObjectMapper mapper,LearningInsightsService insights,GroundedLearningSearch evidence,RetentionService retention)throws IOException{
  this.insights=insights;this.evidence=evidence;this.retention=retention;
  try(var in=new ClassPathResource("learning-graph/nodes.json").getInputStream()){
   var list=mapper.readValue(in,new TypeReference<List<Node>>(){});
   var m=new LinkedHashMap<String,Node>();for(var n:list)if(m.put(n.id(),n)!=null)throw new IllegalStateException("duplicate graph node");
   graph=Collections.unmodifiableMap(m);
  }
  validate(graph);
  validate(overlay(OPTIONAL));
  validateCoverage(mapper,graph);
  for(var n:graph.values())for(var id:n.evidenceIds()){
   var c=evidence.card(id).orElseThrow(()->new IllegalStateException("missing evidence "+id));
   if(!c.domain().equals(n.domain()))throw new IllegalStateException("mismatched evidence domain");
  }
 }
 private Map<String,Node> overlay(List<OptionalEdge> edges){
  var out=new LinkedHashMap<>(graph);
  for(var e:edges){
   var n=out.get(e.target());if(n==null||!out.containsKey(e.prerequisite()))throw new IllegalStateException("optional edge unknown");
   var list=new ArrayList<>(n.prerequisites());list.add(new Edge(e.prerequisite(),"개인화 보조 관계: "+e.reason()));
   out.put(n.id(),new Node(n.id(),n.domain(),n.title(),n.insightKey(),n.href(),n.why(),n.application(),n.aiEra(),n.sourceUrl(),List.copyOf(list),n.evidenceIds()));
  }
  return out;
 }
 private Map<String,Integer> lapseCounts(){
  var schedules=retention.schedules();var lapses=new HashMap<String,Integer>();
  for(var c:retention.cards()){var s=schedules.get(c.id());if(s!=null)lapses.merge(c.nodeId(),s.lapses(),Integer::sum);}
  return lapses;
 }
 private Map<String,Node> effective(Map<String,LearningInsightsService.Concept> records,Map<String,Integer> lapses){
  // Activate only curated optional links. Failure correlation is not a causal discovery.
  var selected=new ArrayList<>(OPTIONAL.stream().filter(e->{
   var c=records.get(graph.get(e.prerequisite()).insightKey());
   return lapses.getOrDefault(e.prerequisite(),0)>=2&&c!=null&&c.status().equals("REVISIT");
  }).toList());
  for(var edge:personalEdges())if(selected.stream().noneMatch(e->e.target().equals(edge.target())&&e.prerequisite().equals(edge.prerequisite())))selected.add(edge);
  return overlay(selected);
 }
 private List<OptionalEdge> personalEdges(){return personalDb==null?List.of():personalDb.query("SELECT target_id,prerequisite_id,reason FROM personal_prerequisites ORDER BY target_id,prerequisite_id",(rs,n)->new OptionalEdge(rs.getString(1),rs.getString(2),rs.getString(3)));}
 public void adopt(String target,String prerequisite,String reason){
  synchronized(personalLock){
   var all=new ArrayList<>(OPTIONAL);all.addAll(personalEdges());
   if(!graph.containsKey(target)||!graph.containsKey(prerequisite)||target.equals(prerequisite)||graph.get(target).prerequisites().stream().anyMatch(e->e.id().equals(prerequisite))||all.stream().anyMatch(e->e.target().equals(target)&&e.prerequisite().equals(prerequisite)))throw new ResponseStatusException(CONFLICT,"이미 연결되었거나 잘못된 관계");
   all.add(new OptionalEdge(target,prerequisite,reason));
   try{validate(overlay(all));}catch(IllegalStateException e){throw new ResponseStatusException(CONFLICT,"순환 관계를 만들 수 없습니다.");}
   personalDb.update("INSERT INTO personal_prerequisites(target_id,prerequisite_id,reason) VALUES(?,?,?)",target,prerequisite,reason);
  }
 }
 public void removePersonal(String target,String prerequisite){synchronized(personalLock){personalDb.update("DELETE FROM personal_prerequisites WHERE target_id=? AND prerequisite_id=?",target,prerequisite);}}
 public List<Personal> personal(){return personalEdges().stream().map(e->new Personal(e.target(),e.prerequisite(),e.reason())).toList();}
 public record Personal(String target,String prerequisite,String reason){}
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
  return new Catalog(dashboard.asOf(),entries,recommended,effective(records,lapseCounts()).values().stream().mapToInt(n->n.prerequisites().size()).sum());
 }
 public Plan plan(String target,int depth,boolean skipConfirmed){
  if(!this.graph.containsKey(target))throw new ResponseStatusException(NOT_FOUND,"학습 단원 없음");
  if(depth<1||depth>6)throw new ResponseStatusException(BAD_REQUEST,"탐색 깊이 1~6");
  return buildPlan(target,depth,skipConfirmed);
 }
 // The long-term planner needs the full prerequisite closure, not the interactive BFS depth cap.
 Plan fullPlan(String target){return fullPlan(target,false);}
 Plan fullPlan(String target,boolean skipObserved){
  if(!graph.containsKey(target))throw new ResponseStatusException(NOT_FOUND,"학습 단원 없음");
  return buildPlan(target,graph.size(),skipObserved);
 }
 private Plan buildPlan(String target,int depth,boolean skipConfirmed){
  var dashboard=insights.dashboard();var records=records(dashboard);
  var lapses=lapseCounts();var graph=effective(records,lapses);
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
