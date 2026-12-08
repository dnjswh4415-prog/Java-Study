package com.example.studycoach.workbench;
import com.example.studycoach.focus.FocusService;
import com.example.studycoach.ai.GlobalAiBudget;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.time.LocalDate;
import java.util.*;
import static org.springframework.http.HttpStatus.*;
@Service
public class DailyLearningService{
 private final JdbcTemplate db;private final ObjectMapper mapper;private final AdaptivePathService paths;private final UnifiedReviewService reviews;private final WorkbenchCatalog catalog;private final FocusService focus;private final GlobalAiBudget budget;
 public DailyLearningService(JdbcTemplate db,ObjectMapper mapper,AdaptivePathService paths,UnifiedReviewService reviews,WorkbenchCatalog catalog,FocusService focus,GlobalAiBudget budget){this.db=db;this.mapper=mapper;this.paths=paths;this.reviews=reviews;this.catalog=catalog;this.focus=focus;this.budget=budget;}
 public Dashboard dashboard(){
  var day=LocalDate.now();var plan=load(day);
  var marks=db.queryForList("SELECT step_id FROM daily_learning_marks WHERE plan_day=? ORDER BY step_id",String.class,day);
  var targets=paths.catalog().targets();var due=reviews.reviews().stream().filter(UnifiedReviewService.Entry::due).count();
  var days=db.query("SELECT plan_day,COUNT(*) FROM daily_learning_marks WHERE plan_day>=? AND plan_day<=? GROUP BY plan_day ORDER BY plan_day",(r,n)->new Day(r.getDate(1).toLocalDate().toString(),r.getInt(2)),day.minusDays(6),day);
  return new Dashboard(day.toString(),plan,marks,targets,due,focus.stats(),focus.current(),budget.status(),days,"완료 체크는 학습 활동에 대한 자기 기록이며 숙련도나 실제 집중 시간의 인증이 아닙니다.");
 }
 @Transactional public Plan create(int minutes,String selected){
  if(minutes<30||minutes>120||minutes%15!=0)throw new ResponseStatusException(BAD_REQUEST,"30~120분, 15분 단위");
  db.queryForObject("SELECT id FROM daily_learning_lock WHERE id=1 FOR UPDATE",Integer.class);
  var day=LocalDate.now();var existing=load(day);if(existing!=null)return existing;
  var cat=paths.catalog();
  var target=(selected==null||selected.isBlank())?cat.recommended().stream().findFirst().orElseGet(()->cat.targets().getFirst()):cat.targets().stream().filter(x->x.id().equals(selected)).findFirst().orElseThrow(()->new ResponseStatusException(NOT_FOUND));
  var path=paths.plan(target.id(),3,true);
  var steps=new ArrayList<Step>();var due=reviews.reviews().stream().filter(UnifiedReviewService.Entry::due).findFirst();
  int review=minutes/6,concept=minutes/3,practice=minutes/3,interview=minutes-review-concept-practice;
  if(due.isPresent()){var d=due.get();steps.add(new Step("review","복습",d.title(),d.href(),review,"복습 기한이 된 기존 기록부터 확인합니다."));}
  else steps.add(new Step("review","인출","자료 없이 핵심 설명","#/retention/"+target.id(),review,"기한이 된 기록이 없으므로 목표 개념 인출을 먼저 합니다."));
  var first=path.steps().getFirst();
  steps.add(new Step("concept","개념",first.title(),first.href(),concept,first.why()+" · "+first.application()));
  var task=catalog.publicCatalog().tasks().stream().filter(t->t.lessonId().equals(target.id())).findFirst();
  var targetStep=path.steps().stream().filter(s->s.id().equals(target.id())).findFirst().orElseThrow();
  steps.add(new Step("practice","실습",target.title(),task.map(t->"#/practice/"+t.id()).orElse(targetStep.href()),practice,"직접 구현 또는 전문 학습실 예측·SQL 실습. AI 코드의 조건과 반례를 실제로 확인하세요."));
  steps.add(new Step("interview","면접",target.title(),"#/interview/"+target.id(),interview,"선택 이유, 내부 동작, 실패 조건, 검증 방법을 자신의 말로 설명하세요."));
  var plan=new Plan(day.toString(),minutes,target.id(),target.title(),target.status(),List.copyOf(steps));
  db.update("INSERT INTO daily_learning_plans(plan_day,minutes,target_id,snapshot) VALUES(?,?,?,?)",day,minutes,target.id(),encode(plan));return plan;
 }
 @Transactional public Plan mark(String step,boolean done){return mark(step,done,null);}
 @Transactional public Plan mark(String step,boolean done,String expectedDay){
  db.queryForObject("SELECT id FROM daily_learning_lock WHERE id=1 FOR UPDATE",Integer.class);
  var day=LocalDate.now();
  if(expectedDay!=null&&!day.toString().equals(expectedDay))throw new ResponseStatusException(CONFLICT,"학습 날짜가 변경되었습니다. 오늘 계획을 다시 조회하세요.");
  var plan=load(day);
  if(plan==null||plan.steps().stream().noneMatch(s->s.id().equals(step)))throw new ResponseStatusException(NOT_FOUND);
  if(done)db.update("MERGE INTO daily_learning_marks(plan_day,step_id) KEY(plan_day,step_id) VALUES(?,?)",day,step);
  else db.update("DELETE FROM daily_learning_marks WHERE plan_day=? AND step_id=?",day,step);
  return plan;
 }
 private Plan load(LocalDate day){var rows=db.queryForList("SELECT snapshot FROM daily_learning_plans WHERE plan_day=?",String.class,day);if(rows.isEmpty())return null;try{return mapper.readValue(rows.getFirst(),Plan.class);}catch(IOException e){throw new IllegalStateException("invalid plan snapshot",e);}}
 private String encode(Plan p){try{return mapper.writeValueAsString(p);}catch(IOException e){throw new IllegalStateException(e);}}
 public record Step(String id,String kind,String title,String href,int minutes,String reason){}
 public record Plan(String day,int minutes,String targetId,String targetTitle,String learningStatus,List<Step> steps){}
 public record Day(String day,int markedSteps){}
 public record Dashboard(String day,Plan plan,List<String> marks,List<AdaptivePathService.Target> targets,long dueReviews,FocusService.Stats focusStats,FocusService.Session focusSession,List<GlobalAiBudget.Pool> budgets,List<Day> activity,String notice){}
}
