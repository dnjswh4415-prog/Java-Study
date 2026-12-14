package com.example.studycoach.workbench;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.time.*;
import java.util.*;
import static org.springframework.http.HttpStatus.*;
@Service
public class RetentionService {
 private final JdbcTemplate jdbc;
 private final Map<String,Card> cards;
 private static final int[] DAYS={1,3,7,14,30};
 private final WorkbenchCatalog lessons;
 public RetentionService(JdbcTemplate jdbc,ObjectMapper mapper,WorkbenchCatalog lessons)throws IOException{
  this.lessons=lessons;
  this.jdbc=jdbc;try(var in=new ClassPathResource("retention/cards.json").getInputStream()){
   List<Card> list=mapper.readValue(in,new TypeReference<List<Card>>(){});var m=new LinkedHashMap<String,Card>();
   for(var c:list)if(m.put(c.id(),c)!=null)throw new IllegalStateException("duplicate retention card");
   cards=Collections.unmodifiableMap(m);
  }
 }
 public List<Card> cards(){return List.copyOf(cards.values());}
 public Map<String,Schedule> schedules(){
  var out=new HashMap<String,Schedule>();
  jdbc.query("SELECT * FROM retention_schedule",rs->{var c=cards.get(rs.getString("card_id"));if(c!=null&&c.revision().equals(rs.getString("revision")))out.put(c.id(),new Schedule(rs.getInt("stage"),rs.getDate("due_date").toLocalDate(),rs.getDate("last_review").toLocalDate(),rs.getInt("attempts"),rs.getInt("lapses")));});return out;
 }
 public Map<String,Rating> latestRatings(){
  var out=new HashMap<String,Rating>();
  jdbc.query("SELECT card_id,revision,rating,assessed_at FROM (SELECT card_id,revision,rating,assessed_at,ROW_NUMBER() OVER(PARTITION BY card_id,revision ORDER BY assessed_at DESC,session_id DESC,position DESC) rn FROM retention_items WHERE rating IS NOT NULL) WHERE rn=1",rs->{var c=cards.get(rs.getString("card_id"));if(c!=null&&c.revision().equals(rs.getString("revision")))out.put(c.id(),new Rating(rs.getString("rating"),rs.getTimestamp("assessed_at").toLocalDateTime()));});return out;
 }
 public record Rating(String rating,LocalDateTime at){}
 private static final List<String> MODES=List.of("MIXED","DUE","NEW","RETRY");
 private static boolean eligible(String mode,Schedule schedule,Rating latest,LocalDate today){
  boolean due=schedule!=null&&!schedule.due().isAfter(today);
  return switch(mode){
   case "MIXED" -> schedule==null||due;
   case "DUE" -> due;
   case "NEW" -> schedule==null;
   case "RETRY" -> latest!=null&&!latest.rating().equals("GOOD");
   default -> false;
  };
 }
 public Catalog catalog(){
  var all=schedules();var now=LocalDate.now();var latest=latestRatings();
  var statuses=cards.values().stream().map(c->{
   var schedule=all.get(c.id());
   var modes=MODES.stream().filter(mode->eligible(mode,schedule,latest.get(c.id()),now)).toList();
   return new CardStatus(c.id(),c.nodeId(),c.domain(),c.title(),c.kind(),schedule,modes);
  }).toList();
  return new Catalog(cards.size(),(int)statuses.stream().filter(s->s.eligibleModes().contains("DUE")).count(),
    cards.size()-all.size(),all.values().stream().mapToInt(Schedule::attempts).sum(),statuses);
 }
 @Transactional
 public Session start(String domain,int count,String mode,String nodeId){
  if(!Set.of("ALL","JAVA","SPRING","MYSQL","H2").contains(domain)||!MODES.contains(mode)||count<1||count>30)throw bad();
  var schedules=schedules();var now=LocalDate.now();var due=new ArrayList<Card>();var fresh=new ArrayList<Card>();var latest=latestRatings();
  for(var c:cards.values()){
   if(!domain.equals("ALL")&&!c.domain().equals(domain)||nodeId!=null&&!nodeId.isBlank()&&!c.nodeId().equals(nodeId))continue;
   var schedule=schedules.get(c.id());
   if(!eligible(mode,schedule,latest.get(c.id()),now))continue;
   if(schedule==null)fresh.add(c);else due.add(c);
  }
  Collections.shuffle(due);Collections.shuffle(fresh);
  due.sort(Comparator.comparing(c->schedules.get(c.id()).due()));
  var selected=new ArrayList<>(due);
  selected.addAll(fresh);
  if(selected.isEmpty())throw new ResponseStatusException(CONFLICT,"해당 조건의 기한 도래/신규 문제가 없습니다.");
  var items=selected.stream().limit(count).toList();String id=UUID.randomUUID().toString();
  jdbc.update("INSERT INTO retention_sessions(id,created_at,status) VALUES(?,CURRENT_TIMESTAMP,'OPEN')",id);
  int pos=0;for(var c:items)jdbc.update("INSERT INTO retention_items(session_id,position,card_id,revision) VALUES(?,?,?,?)",id,pos++,c.id(),c.revision());
  return session(id);
 }
 @Transactional(readOnly=true)
 public Session session(String id){
  var state=jdbc.query("SELECT status FROM retention_sessions WHERE id=?",(rs,n)->rs.getString(1),id);
  if(state.isEmpty())throw new ResponseStatusException(NOT_FOUND);
  var items=jdbc.query("""
    SELECT i.*, s.due_date AS current_due
    FROM retention_items i
    LEFT JOIN retention_schedule s ON s.card_id=i.card_id AND s.revision=i.revision
    WHERE i.session_id=? ORDER BY i.position
    """,(rs,n)->{
   var c=cards.get(rs.getString("card_id"));if(c==null||!c.revision().equals(rs.getString("revision")))throw new ResponseStatusException(CONFLICT,"문항 버전 변경");
   String answer=rs.getString("answer"),rating=rs.getString("rating");
   return new Item(rs.getInt("position"),c.id(),c.nodeId(),c.domain(),c.title(),c.kind(),c.prompt(),answer,answer==null?null:c.reference(),answer==null?null:c.rubric(),rating,
     rating==null?null:rs.getString("rating_origin"),rating==null?null:rs.getObject("current_due",LocalDate.class),
     "RECALL".equals(c.kind())?lessons.predictionCode(c.nodeId(),c.prompt()):null);
  },id);
  return new Session(id,state.getFirst(),items);
 }
 private Item current(String id,int pos){
  // Serialize all session mutations on the same row and require sequential completion.
  var state=jdbc.query("SELECT status FROM retention_sessions WHERE id=? FOR UPDATE",(rs,n)->rs.getString(1),id);
  if(state.isEmpty())throw new ResponseStatusException(NOT_FOUND);
  var s=session(id);if(!s.status().equals("OPEN"))throw conflict();
  var current=s.items().stream().filter(i->i.rating()==null).findFirst().orElseThrow(RetentionService::conflict);
  if(current.position()!=pos)throw conflict();return current;
 }
 @Transactional
 public Session answer(String id,int pos,String answer){
  if(answer==null||answer.isBlank()||answer.length()>3000)throw bad();
  var item=current(id,pos);if(item.answer()!=null)throw conflict();
  jdbc.update("UPDATE retention_items SET answer=? WHERE session_id=? AND position=?",answer.strip(),id,pos);return session(id);
 }
 @Transactional
 public Session rate(String id,int pos,String rating){return rateInternal(id,pos,rating,"SELF");}
 @Transactional public Session rateFromModel(String id,int pos,String rating){
  if(!Set.of("AGAIN","HARD").contains(rating))throw bad();
  return rateInternal(id,pos,rating,"AI_CONSERVATIVE");
 }
 private Session rateInternal(String id,int pos,String rating,String origin){
  if(!Set.of("AGAIN","HARD","GOOD").contains(rating))throw bad();
  jdbc.queryForObject("SELECT id FROM retention_write_lock WHERE id=1 FOR UPDATE",Integer.class);
  var item=current(id,pos);if(item.answer()==null)throw conflict();
  var card=cards.get(item.cardId());var now=LocalDate.now();
  // A per-card row is created once, then locked before reading/updating schedule.
  jdbc.update("INSERT INTO retention_schedule(card_id,revision,stage,due_date,last_review,attempts,lapses) SELECT ?,?,0,?,?,0,0 WHERE NOT EXISTS(SELECT 1 FROM retention_schedule WHERE card_id=?)",card.id(),card.revision(),now,now,card.id());
  var old=jdbc.queryForObject("SELECT * FROM retention_schedule WHERE card_id=? FOR UPDATE",(rs,n)->rs.getString("revision").equals(card.revision())&&rs.getInt("attempts")>0?new Schedule(rs.getInt("stage"),rs.getDate("due_date").toLocalDate(),rs.getDate("last_review").toLocalDate(),rs.getInt("attempts"),rs.getInt("lapses")):new Schedule(0,now,now,0,0),card.id());
  var next=advance(old,rating,now);
  jdbc.update("UPDATE retention_schedule SET revision=?,stage=?,due_date=?,last_review=?,attempts=?,lapses=? WHERE card_id=?",card.revision(),next.stage(),next.due(),next.lastReview(),next.attempts(),next.lapses(),card.id());
  jdbc.update("UPDATE retention_items SET rating=?,rating_origin=?,assessed_at=CURRENT_TIMESTAMP WHERE session_id=? AND position=?",rating,origin,id,pos);
  if(jdbc.queryForObject("SELECT COUNT(*) FROM retention_items WHERE session_id=? AND rating IS NULL",Integer.class,id)==0)jdbc.update("UPDATE retention_sessions SET status='DONE' WHERE id=?",id);
  return session(id);
 }
 static Schedule advance(Schedule old,String rating,LocalDate now){
  boolean due=!now.isBefore(old.due());int stage=old.stage();LocalDate next=old.due();
  if(rating.equals("AGAIN")){stage=0;next=now.plusDays(1);}
  else if(rating.equals("HARD")){stage=Math.max(0,stage-1);next=now.plusDays(1);}
  else if(old.attempts()==0){stage=0;next=now.plusDays(1);}
  else if(due&&now.isAfter(old.lastReview())){stage=Math.min(DAYS.length-1,stage+1);next=now.plusDays(DAYS[stage]);}
  return new Schedule(stage,next,now,old.attempts()+1,old.lapses()+(rating.equals("AGAIN")?1:0));
 }
 public List<History> history(){return jdbc.query("SELECT id,status,created_at FROM retention_sessions ORDER BY created_at DESC,id DESC LIMIT 30",(rs,n)->new History(rs.getString(1),rs.getString(2),rs.getTimestamp(3).toLocalDateTime().toString()));}
 private static ResponseStatusException bad(){return new ResponseStatusException(BAD_REQUEST);}
 private static ResponseStatusException conflict(){return new ResponseStatusException(CONFLICT,"이미 제출했거나 순서가 바뀌었습니다. 세션을 다시 열어 주세요.");}
 public record Card(String id,String nodeId,String domain,String title,String kind,String prompt,String reference,String rubric,String revision){}
 public record Schedule(int stage,LocalDate due,LocalDate lastReview,int attempts,int lapses){}
 public record CardStatus(String id,String nodeId,String domain,String title,String kind,Schedule schedule,List<String> eligibleModes){}
 public record Catalog(int total,int due,int fresh,int attempts,List<CardStatus> cards){}
 public record Item(int position,String cardId,String nodeId,String domain,String title,String kind,String prompt,String answer,String reference,String rubric,String rating,String ratingOrigin,LocalDate currentDue,String example){}
 public record Session(String id,String status,List<Item> items){}
 public record History(String id,String status,String createdAt){}
}
