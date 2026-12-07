package com.example.studycoach.workbench;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDate;
import java.util.*;
import static org.springframework.http.HttpStatus.*;

/** Read-only, rolling plan. No completion marks, AI calls or inferred mastery. */
@Service
public class LongTermCurriculumService {
 private final AdaptivePathService paths;
 private final UnifiedReviewService reviews;
 private final WorkbenchCatalog catalog;
 private final RetentionService retention;
 @org.springframework.beans.factory.annotation.Autowired private StudyActivityService activity;
 public LongTermCurriculumService(AdaptivePathService paths,UnifiedReviewService reviews,WorkbenchCatalog catalog,RetentionService retention){
  this.paths=paths;this.reviews=reviews;this.catalog=catalog;this.retention=retention;
 }
 @Transactional(readOnly=true)
 public Roadmap preview(String target,int days,int minutes){return preview(target,days,minutes,false);}
 @Transactional(readOnly=true)
 public Roadmap preview(String target,int days,int minutes,boolean skipObserved){
  return preview(target,days,minutes,skipObserved,Set.of());
 }
 @Transactional(readOnly=true)
 public Roadmap preview(String target,int days,int minutes,boolean skipObserved,Set<String> previouslyMarked){
  validateBudget(days,minutes);
  var choices=paths.catalog();
  var selected=(target==null||target.isBlank())?
    choices.recommended().stream().findFirst().orElseGet(()->choices.targets().getFirst()):
    choices.targets().stream().filter(t->t.id().equals(target)).findFirst().orElseThrow(()->new ResponseStatusException(NOT_FOUND,"학습 목표 없음"));
  var path=paths.fullPlan(selected.id(),false);
  var deferred=path.steps().stream().filter(s->!s.id().equals(selected.id())&&((skipObserved&&s.status().equals("MULTIPLE_MODES"))||(previouslyMarked.contains(s.id())&&Set.of("ONE_MODE","MULTIPLE_MODES").contains(s.status())))).toList();
  var deferredIds=deferred.stream().map(AdaptivePathService.Step::id).collect(java.util.stream.Collectors.toSet());
  var remaining=path.steps().stream().filter(s->!deferredIds.contains(s.id())).toList();
  var practice=new HashMap<String,String>();
  for(var task:catalog.publicCatalog().tasks())practice.putIfAbsent(task.lessonId(),"#/practice/"+task.id());
  var schedules=retention.schedules();var lapses=new HashMap<String,Integer>();
  for(var card:retention.cards()){var observed=schedules.get(card.id());if(observed!=null)lapses.merge(card.nodeId(),observed.lapses(),Integer::sum);}
  var observed=activity==null?List.<StudyActivityService.Observation>of():activity.observations();
  return schedule(LocalDate.now(),selected,remaining,reviews.reviews(),practice,days,minutes,deferred,lapses,observed);
 }
 static void validateBudget(int days,int minutes){
  if(!Set.of(7,14,28).contains(days)||minutes<30||minutes>120||minutes%15!=0)
   throw new ResponseStatusException(BAD_REQUEST,"기간 7/14/28일, 하루 30~120분(15분 단위)");
 }
 static Roadmap schedule(LocalDate start,AdaptivePathService.Target target,List<AdaptivePathService.Step> path,
                         List<UnifiedReviewService.Entry> reviews,Map<String,String> practice,int days,int minutes){
  return schedule(start,target,path,reviews,practice,days,minutes,List.of());
 }
 static Roadmap schedule(LocalDate start,AdaptivePathService.Target target,List<AdaptivePathService.Step> path,
                         List<UnifiedReviewService.Entry> reviews,Map<String,String> practice,int days,int minutes,
                         List<AdaptivePathService.Step> deferred){
  return schedule(start,target,path,reviews,practice,days,minutes,deferred,Map.of());
 }
 static Roadmap schedule(LocalDate start,AdaptivePathService.Target target,List<AdaptivePathService.Step> path,
                         List<UnifiedReviewService.Entry> reviews,Map<String,String> practice,int days,int minutes,
                         List<AdaptivePathService.Step> deferred,Map<String,Integer> lapses){
  return schedule(start,target,path,reviews,practice,days,minutes,deferred,lapses,List.of());
 }
 static Roadmap schedule(LocalDate start,AdaptivePathService.Target target,List<AdaptivePathService.Step> path,
                         List<UnifiedReviewService.Entry> reviews,Map<String,String> practice,int days,int minutes,
                         List<AdaptivePathService.Step> deferred,Map<String,Integer> lapses,List<StudyActivityService.Observation> observed){
  validateBudget(days,minutes);
  // Same route may represent multiple retention cards. Count them separately; allocate one session estimate per record.
  var pending=new ArrayList<>(reviews);
  pending.sort(Comparator.comparing(UnifiedReviewService.Entry::dueAt).thenComparing(UnifiedReviewService.Entry::type).thenComparing(UnifiedReviewService.Entry::id));
  int reviewSlots=Math.min(3,minutes/30),next=0,reviewRecords=0;
  var calendar=new ArrayList<Day>();
  var scheduledNodes=new HashSet<String>();
  for(var step:deferred)scheduledNodes.add(step.id());
  for(int i=0;i<days;i++){
   LocalDate date=start.plusDays(i);
   var activities=new ArrayList<Activity>();
   int allotted=0,slots=0;
   for(var it=pending.iterator();it.hasNext()&&slots<reviewSlots;){
    var item=it.next();
    if(!eligible(item,start,date))continue;
    activities.add(new Activity("REVIEW",null,item.title(),item.href(),10,"기존 "+item.type()+" 복습 · "+item.dueAt()+" · "+item.note()));
    it.remove();slots++;reviewRecords++;allotted+=10;
   }
   String nodeId=null;
   if(next<path.size()){
    var step=path.get(next++);
    if(step.prerequisites().stream().anyMatch(p->!scheduledNodes.contains(p.id())))
     throw new IllegalStateException("prerequisite ordering violated");
    scheduledNodes.add(step.id());nodeId=step.id();
    int remaining=minutes-allotted;
    boolean weakness=step.status().equals("REVISIT");
    boolean recurring=weakness&&lapses.getOrDefault(step.id(),0)>=2;
    int baseline=StudyActivityService.conceptMinutes(remaining,step.status(),recurring,List.of());
    int concept=StudyActivityService.conceptMinutes(remaining,step.status(),recurring,observed.stream().filter(o->o.nodeId().equals(step.id())).toList()),exercise=remaining-concept;
    activities.add(new Activity("CONCEPT",step.id(),step.title(),step.href(),concept,
      "현재 관찰: "+step.status()+" · "+step.why()));
    String exerciseHref=practice.getOrDefault(step.id(),step.href());
    if(Set.of("REVISIT","DUE","ONE_MODE").contains(step.status())&&step.next()!=null)
     exerciseHref=step.next().href();
    activities.add(new Activity("PRACTICE",step.id(),step.title(),exerciseHref,exercise,
      (concept!=baseline?"최근 28일 관찰된 학습 시간의 편중과 현재 실패 신호를 반영해 배분을 조정했습니다. ":"")+(recurring?"인출 일정의 누적 lapse 2회 이상 및 현재 실패 신호로 집중 재학습합니다. ":weakness?"현재 실패 신호가 있어 실습 시간을 늘립니다. ":"")+(step.next()==null?"직접 구현 및 반례 검증":step.next().reason())+" · "+step.application()));
    allotted+=remaining;
   }else if(i>0&&i%3==0){
    int remaining=minutes-allotted;
    activities.add(new Activity("TRANSFER",target.id(),target.title(),"#/interview/"+target.id(),remaining,
      "계획상 모든 선수 단원을 배치했습니다. 실제로 학습했는지 먼저 확인하고, 새로운 조건으로 설명·구현하세요."));
    allotted+=remaining;
   }else{
    int remaining=minutes-allotted;
    activities.add(new Activity("BUFFER",null,"보충 학습·휴식·미완료 과제",null,remaining,
      "예정된 새 단원이 없습니다. 진도 미달 시 보충하고 복습 기록을 바꾼 뒤 계획을 다시 계산하세요."));
    allotted+=remaining;
   }
   if((i+1)%7==0){
    // A weekly checkpoint replaces a portion of concept/practice or buffer time, not additional budget.
    int last=activities.size()-1;var a=activities.get(last);
    int checkpoint=Math.min(10,Math.max(0,a.minutes()-5));
    if(checkpoint>0){activities.set(last,new Activity(a.kind(),a.nodeId(),a.title(),a.href(),a.minutes()-checkpoint,a.reason()));
     activities.add(new Activity("CHECKPOINT",target.id(),"주간 누적 인출 확인","#/retention",checkpoint,"기존 누적 인출 시험을 열어 자료 없이 먼저 답변하세요. 별도 자기평가 기록으로 남습니다."));}
   }
   calendar.add(new Day(date.toString(),nodeId,allotted,List.copyOf(activities)));
  }
  long backlog=pending.stream().filter(r->eligible(r,start,start.plusDays(days-1))).count();
  return new Roadmap(start.toString(),target.id(),target.title(),days,minutes,path.size()+deferred.size(),next,reviewRecords,backlog,
   deferred.stream().map(s->new Remaining(s.id(),s.title(),s.status())).toList(),
   path.subList(next,path.size()).stream().map(s->new Remaining(s.id(),s.title(),s.status())).toList(),
   List.copyOf(calendar),"현재 기록의 읽기 전용 예상 계획입니다. 하루 한 단원, 복습 한 건당 10분 추정. 미래 신규 복습은 예측하지 않으며 예정된 학습 및 관찰·이전 활동 표시를 근거로 한 생략은 완료나 숙련도를 의미하지 않습니다. 오늘 계획 및 기존 기록을 변경하지 않습니다.");
 }
 private static boolean eligible(UnifiedReviewService.Entry entry,LocalDate start,LocalDate date){
  // Timestamp-based reviews that become due later today are included as a day-level estimate.
  return (entry.due()&&!date.isBefore(start))||!LocalDate.parse(entry.dueAt().substring(0,10)).isAfter(date);
 }
 public record Activity(String kind,String nodeId,String title,String href,int minutes,String reason){}
 public record Day(String date,String nodeId,int plannedMinutes,List<Activity> activities){}
 public record Remaining(String id,String title,String status){}
 public record Roadmap(String asOf,String targetId,String targetTitle,int days,int dailyMinutes,int totalNodes,int scheduledNodes,int scheduledReviewRecords,long remainingReviewRecords,List<Remaining> deferredNodes,List<Remaining> remainingNodes,List<Day> calendar,String notice){}
}
