package com.example.studycoach.workbench;

import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import java.sql.*;
import java.util.*;
import java.util.concurrent.Semaphore;
import java.util.regex.Pattern;
import static org.springframework.http.HttpStatus.*;

/** Bounded SQL exercises, not a general SQL console. Dedicated disposable schema only. */
@Component
public class MysqlMutationEngine {
 private final MysqlCourseEngine engine;
 private final Semaphore slot=new Semaphore(1);
 private static final String CREATE="CREATE TABLE reservations (id INT PRIMARY KEY, product_id INT NOT NULL, quantity INT NOT NULL CHECK (quantity > 0), FOREIGN KEY (product_id) REFERENCES stock(id)) ENGINE=InnoDB";
 private static final String UPDATE="UPDATE stock SET quantity\\s*=\\s*(?:quantity\\s*[-+]\\s*)?[0-9]{1,3} WHERE id\\s*=\\s*1";
 private static final String INSERT="INSERT INTO reservations\\s*\\(\\s*id\\s*,\\s*product_id\\s*,\\s*quantity\\s*\\) VALUES\\s*\\(\\s*[0-9]{1,3}\\s*,\\s*[0-9]{1,3}\\s*,\\s*[0-9]{1,3}\\s*\\)";
 private static final String DELETE="DELETE FROM reservations WHERE id\\s*=\\s*[0-9]{1,3}";
 public MysqlMutationEngine(MysqlCourseEngine engine){this.engine=engine;}
 public static boolean supports(String id){return Set.of("design","dml","transaction").contains(id);}
 static List<String> validate(String id,String raw){
  if(!supports(id)||raw==null||raw.length()>5000||!raw.matches("[A-Za-z0-9_(),=<>+*; \\t\\r\\n-]+"))
   throw bad();
  if(raw.contains("--")||raw.contains("/*"))throw bad();
  var parts=Arrays.stream(raw.strip().split(";",-1)).map(s->s.strip().replaceAll("\\s+"," ")).toList();
  var commands=new ArrayList<>(parts);
  if(!commands.isEmpty()&&commands.getLast().isEmpty())commands.removeLast();
  if(commands.isEmpty()||commands.size()>8)throw bad();
  if(id.equals("design")){
   if(commands.size()!=1)throw bad();
   // Allow a small table-definition grammar; no AS SELECT, cross-schema names, or arbitrary functions.
   var s=commands.getFirst();
   var m=Pattern.compile("(?i)^CREATE TABLE reservations\\s*\\((.*)\\)\\s*(?:ENGINE\\s*=\\s*InnoDB)?$").matcher(s);
   if(!m.matches())throw bad();
   String body=m.group(1);
   if(!body.matches("(?i)[A-Za-z0-9_(), >]+"))throw bad();
   var fields=body.split(",");
   if(fields.length<3||fields.length>4)throw bad();
   var allowed=Set.of("ID INT PRIMARY KEY","PRODUCT_ID INT NOT NULL","QUANTITY INT NOT NULL","QUANTITY INT NOT NULL CHECK (QUANTITY > 0)","FOREIGN KEY (PRODUCT_ID) REFERENCES STOCK(ID)");
   var seen=new HashSet<String>();
   for(String field:fields){String f=field.strip().toUpperCase(Locale.ROOT);if(!allowed.contains(f)||!seen.add(f))throw bad();}
   if(!seen.contains("ID INT PRIMARY KEY")||!seen.contains("PRODUCT_ID INT NOT NULL")||
       !(seen.contains("QUANTITY INT NOT NULL")||seen.contains("QUANTITY INT NOT NULL CHECK (QUANTITY > 0)")))throw bad();
  }else{
   for(String s:commands){
    boolean update=s.matches("(?i)"+UPDATE);
    boolean dml=id.equals("dml")&&(s.matches("(?i)"+INSERT)||s.matches("(?i)"+DELETE));
    boolean tx=id.equals("transaction")&&s.matches("(?i)START TRANSACTION|COMMIT|ROLLBACK");
    if(!update&&!dml&&!tx)throw bad();
   }
  }
  return commands;
 }
 private static ResponseStatusException bad(){return new ResponseStatusException(BAD_REQUEST,"해당 문제의 허용 문장·테이블·열 형식을 확인하세요.");}
 private Connection open()throws SQLException{return MysqlCourseEngine.open("course_mutation","course_mutator","course-mutator-local-only");}
 public Outcome run(String id,String raw,boolean second){
  var commands=validate(id,raw);
  if(!engine.enabled())throw new ResponseStatusException(SERVICE_UNAVAILABLE,"MySQL 실습 비활성");
  if(!slot.tryAcquire())throw new ResponseStatusException(TOO_MANY_REQUESTS);
  int initial=second?9:5;
  try(var c=open()){
   try{
    reset(c,initial,id);
    return switch(id){
     case "design" -> design(c,commands.getFirst());
     case "dml" -> dml(c,commands,initial);
     case "transaction" -> transaction(c,commands,initial);
     default -> throw bad();
    };
   }finally{
    // No submitted command has a path to another schema. Restore even after an invalid statement.
    if(!c.getAutoCommit())c.rollback();c.setAutoCommit(true);reset(c,5,"design");
   }
  }catch(SQLException e){
   String state=e.getSQLState();
   if(state!=null&&state.startsWith("08"))throw new ResponseStatusException(SERVICE_UNAVAILABLE,"MySQL 연결 실패");
   throw new ResponseStatusException(UNPROCESSABLE_ENTITY,"MySQL 실행 또는 실습 초기화 오류 (코드 "+e.getErrorCode()+")");
  }finally{slot.release();}
 }
 private void reset(Connection c,int n,String id)throws SQLException{
  c.setAutoCommit(true);
  exec(c,"DROP TABLE IF EXISTS reservations");exec(c,"DELETE FROM stock");exec(c,"INSERT INTO stock VALUES(1,"+n+"),(2,8)");
  if(id.equals("dml")){exec(c,CREATE);exec(c,"INSERT INTO reservations VALUES(99,2,1)");}
 }
 private void exec(Connection c,String sql)throws SQLException{try(var st=c.createStatement()){st.setQueryTimeout(4);st.execute(sql);}}
 private int scalar(Connection c,String sql)throws SQLException{try(var st=c.createStatement()){st.setQueryTimeout(4);try(var rs=st.executeQuery(sql)){if(!rs.next())throw new SQLException("missing observation");return rs.getInt(1);}}}
 private boolean rejects(Connection c,String sql,int expected)throws SQLException{
  try{exec(c,sql);return false;}catch(SQLException e){if(e.getErrorCode()==expected)return true;throw e;}
 }
 private Outcome design(Connection c,String sql)throws SQLException{
  exec(c,sql);exec(c,"INSERT INTO reservations VALUES(1,1,2)");
  boolean pk=rejects(c,"INSERT INTO reservations VALUES(1,1,1)",1062);
  boolean fk=rejects(c,"INSERT INTO reservations VALUES(2,999,1)",1452);
  boolean check=rejects(c,"INSERT INTO reservations VALUES(3,1,0)",3819);
  return new Outcome(pk&&fk&&check,List.of("기본키 중복 거부: "+pk,"외래키 위반 거부: "+fk,"0 수량 거부: "+check));
 }
 private Outcome dml(Connection c,List<String> commands,int initial)throws SQLException{
  for(String s:commands)exec(c,s);
  int qty=scalar(c,"SELECT quantity FROM stock WHERE id=1");
  int reservation=scalar(c,"SELECT COUNT(*) FROM reservations WHERE id=10 AND product_id=1 AND quantity=2");
  int total=scalar(c,"SELECT COUNT(*) FROM reservations");
  boolean ok=qty==initial-2&&reservation==1&&total==1&&scalar(c,"SELECT quantity FROM stock WHERE id=2")==8;
  return new Outcome(ok,List.of("상품 1 재고: "+qty,"새 예약 일치: "+reservation,"전체 예약: "+total));
 }
 private Outcome transaction(Connection c,List<String> commands,int initial)throws SQLException{
  boolean active=false,rolled=false,committed=false,correct=true;
  var trace=new ArrayList<String>();
  try(var observer=open()){
   for(String s:commands){
    if(s.equalsIgnoreCase("START TRANSACTION")){
     if(active)throw bad();c.setAutoCommit(false);active=true;
    }else if(s.equalsIgnoreCase("ROLLBACK")){
     if(!active||rolled||committed)throw bad();
     correct &= scalar(c,"SELECT quantity FROM stock WHERE id=1")==initial-2;
     correct &= scalar(observer,"SELECT quantity FROM stock WHERE id=1")==initial;
     c.rollback();c.setAutoCommit(true);active=false;rolled=true;
     int n=scalar(observer,"SELECT quantity FROM stock WHERE id=1");correct &= n==initial;trace.add("ROLLBACK 후 외부 연결 재고: "+n);
    }else if(s.equalsIgnoreCase("COMMIT")){
     if(!active||!rolled||committed)throw bad();
     correct &= scalar(observer,"SELECT quantity FROM stock WHERE id=1")==initial;
     c.commit();c.setAutoCommit(true);active=false;committed=true;
     int n=scalar(observer,"SELECT quantity FROM stock WHERE id=1");correct &= n==initial-1;trace.add("COMMIT 후 외부 연결 재고: "+n);
    }else{if(!active)throw bad();exec(c,s);}
   }
   return new Outcome(correct&&rolled&&committed&&!active,trace);
  }
 }
 public record Outcome(boolean passed,List<String> observations){}
}
