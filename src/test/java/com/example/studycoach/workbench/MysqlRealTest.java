package com.example.studycoach.workbench;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest(properties="coach.mysql-course.enabled=true") @ActiveProfiles("test") @AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named="MYSQL_SMOKE",matches="true")
class MysqlRealTest {
 @Test void joinExamplesKeepPendingOnlyAndMissingPaymentsDistinct() throws Exception {
  var mapper=new ObjectMapper();
  var fixture=mapper.readTree(java.nio.file.Path.of("frontend/src/joinEvidence.json").toFile());
  var expected=Map.of(
    "where",List.of(List.of(1,2)),
    "null",List.of(List.of(1,2),List.of(3,0)),
    "star",List.of(List.of(1,2),List.of(2,1),List.of(3,1)),
    "match",List.of(List.of(1,2),List.of(2,0),List.of(3,0)));
  var seen=new HashSet<String>();
  try(var connection=reader();var statement=connection.createStatement()){
   assertTrue(connection.getMetaData().getDatabaseProductVersion().startsWith("8.4."));
   for(var item:fixture.required("cases")){
    String id=item.required("id").asText();
    assertTrue(seen.add(id));
    String sql=fixture.required("seed").asText()+"\n"+item.required("sql").asText();
    assertTrue(sql.startsWith("WITH customers AS (")&&!sql.contains(";"));
    try(var result=statement.executeQuery(sql)){
     assertEquals(2,result.getMetaData().getColumnCount());
     var rows=new ArrayList<List<Integer>>();
     while(result.next())rows.add(List.of(result.getInt(1),result.getInt(2)));
     assertEquals(expected.get(id),rows,id);
     assertEquals(item.required("rows"),mapper.valueToTree(rows),id);
    }
   }
  }
  assertEquals(expected.keySet(),seen);
 }
 @Test void compositeIndexPlansAndSeparateSelectsMatchTheLesson() throws Exception {
  var mapper=new ObjectMapper();
  var cases=mapper.readTree(java.nio.file.Path.of("frontend/src/indexEvidence.json").toFile());
  assertEquals(4,cases.size());
  try(var connection=lab();var statement=connection.createStatement()){
   assertTrue(connection.getMetaData().getDatabaseProductVersion().startsWith("8.4."));
   try(var stock=statement.executeQuery("SELECT id,category,quantity FROM stock ORDER BY id")){
    var data=new ArrayList<String>();
    while(stock.next())data.add(stock.getInt(1)+" "+stock.getString(2)+" "+stock.getInt(3));
    assertEquals(List.of("1 A 5","2 A 5","3 B 2"),data);
   }
   for(var row:cases){
    String query=row.required("sql").asText();
    assertTrue(query.startsWith("SELECT id FROM stock ")&&!query.contains(";"));
    try(var plan=statement.executeQuery("EXPLAIN "+query)){
     assertTrue(plan.next());
     String access=plan.getString("type");
     String recorded=row.required("access").asText();
     // The same three rows produced both access paths in MySQL 8.4.6.
     if(query.equals("SELECT id FROM stock WHERE category='A' AND quantity>=5")){
      assertEquals("range",recorded);
      assertEquals("index",row.required("ciAccess").asText());
      assertTrue(Set.of(recorded,row.get("ciAccess").asText()).contains(access),query+" type="+access);
     }else assertEquals(recorded,access,query);
     System.out.println(query+" type="+access+" key="+plan.getString("key"));
     assertEquals(row.required("candidate").asText(null),plan.getString("possible_keys"),query);
     assertEquals(row.required("chosen").asText(null),plan.getString("key"),query);
     assertFalse(plan.next());
    }
    try(var result=statement.executeQuery(query)){
     var ids=new ArrayList<Integer>();
     while(result.next())ids.add(result.getInt(1));
     Collections.sort(ids);
     assertEquals(row.required("ids"),mapper.valueToTree(ids),query);
    }
   }
  }
 }
 @Test void reproduceLockReplay() throws Exception {
  String read = "SELECT quantity FROM stock WHERE id=1";
  String explain = "EXPLAIN " + read + " FOR UPDATE";
  String write = "UPDATE stock SET quantity=3 WHERE id=1";
  String lock = read + " FOR UPDATE NOWAIT";
  var rows = new ArrayList<List<String>>();
  try (var a = lab(); var b = lab(); var first = a.createStatement(); var second = b.createStatement()) {
   b.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
   a.setAutoCommit(false);
   b.setAutoCommit(false);
   try {
    try (var plan = first.executeQuery(explain)) {
     assertTrue(plan.next());
     rows.add(List.of("A", explain, plan.getString("key")));
    }
    rows.add(List.of("A", write, String.valueOf(first.executeUpdate(write))));
    rows.add(List.of("A", read, scalar(first, read)));
    rows.add(List.of("B", read, scalar(second, read)));
    var conflict = assertThrows(SQLException.class, () -> scalar(second, lock));
    assertEquals(3572, conflict.getErrorCode());
    rows.add(List.of("B", lock, String.valueOf(conflict.getErrorCode())));
    a.rollback();
    rows.add(List.of("A", "ROLLBACK", "OK"));
    rows.add(List.of("B", lock, scalar(second, lock)));
   } finally {
    b.rollback();
    a.rollback();
   }
  }
  assertEquals(mapper.readTree(new java.io.File("frontend/src/mysqlLockTrace.json")), mapper.valueToTree(rows));
 }

 private String scalar(Statement statement, String sql) throws SQLException {
  try (var result = statement.executeQuery(sql)) {
   assertTrue(result.next());
   return result.getString(1);
  }
 }
 @Autowired MysqlCourseEngine engine;
 @Autowired MockMvc mvc;
 @Autowired ObjectMapper mapper;
 private Connection lab()throws SQLException{return MysqlCourseEngine.open("course_lab","course_operator","course-operator-local-only");}
 private Connection reader()throws SQLException{return MysqlCourseEngine.open("course_a","course_a","course-reader-local-only");}
 private void exec(Connection c,String sql)throws SQLException{try(var st=c.createStatement()){st.executeUpdate(sql);}}
 private int qty(Connection c,long id)throws SQLException{try(var ps=c.prepareStatement("SELECT quantity FROM stock WHERE id=?")){ps.setLong(1,id);try(var rs=ps.executeQuery()){assertTrue(rs.next());return rs.getInt(1);}}}
 @BeforeEach void reset()throws SQLException{try(var c=lab()){exec(c,"DELETE FROM reservations");exec(c,"UPDATE stock SET quantity=5 WHERE id IN (1,2)");}}
 @Test void sixSolutionsGradeAgainstActualMySQL()throws Exception{
  Map<String,String> queries=Map.of(
   "select","SELECT id,name FROM products WHERE stock>0 ORDER BY id",
   "join","SELECT p.id,o.id FROM products p LEFT JOIN orders o ON o.product_id=p.id ORDER BY p.id,o.id",
   "aggregate","SELECT p.id,COUNT(o.id) FROM products p LEFT JOIN orders o ON p.id=o.product_id GROUP BY p.id ORDER BY p.id",
   "subquery","SELECT p.id FROM products p WHERE EXISTS (SELECT 1 FROM orders o WHERE o.product_id=p.id AND o.status='PAID') ORDER BY p.id",
   "cte","WITH paid AS (SELECT product_id,SUM(quantity) qty FROM orders WHERE status='PAID' GROUP BY product_id) SELECT product_id,qty FROM paid ORDER BY product_id",
   "window","SELECT id,product_id,ROW_NUMBER() OVER(PARTITION BY product_id ORDER BY quantity DESC,id) FROM orders ORDER BY product_id,id");
  for(var e:queries.entrySet())mvc.perform(post("/api/workbench/mysql-course/"+e.getKey()+"/run").contentType(MediaType.APPLICATION_JSON)
   .content(mapper.writeValueAsString(Map.of("sql",e.getValue(),"submit",true,"revision","mysql84-v1"))))
   .andExpect(status().isOk()).andExpect(jsonPath("$.passed").value(2));
  try(var c=reader();var st=c.createStatement();var rs=st.executeQuery("SELECT VERSION()")){assertTrue(rs.next());assertTrue(rs.getString(1).startsWith("8.4."));}
 }
 @Test void readerCannotWriteOrAccessOtherSchemas()throws Exception{
  try(var c=reader();var st=c.createStatement()){
   assertThrows(SQLException.class,()->st.executeUpdate("UPDATE products SET stock=99"));
   assertThrows(SQLException.class,()->st.executeQuery("SELECT * FROM course_b.products"));
   assertThrows(SQLException.class,()->st.executeQuery("SELECT * FROM course_lab.stock"));
  }
  assertEquals(List.of(List.of("1","Pen"),List.of("3","Book")),engine.run("SELECT id,name FROM products WHERE stock>0 ORDER BY id",false));
 }
 @Test void constraintsAndPreparedStatements()throws Exception{
  try(var c=lab()){
   assertThrows(SQLException.class,()->exec(c,"INSERT INTO reservations VALUES(1,999,1)"));
   assertThrows(SQLException.class,()->exec(c,"INSERT INTO reservations VALUES(1,1,0)"));
   assertThrows(SQLException.class,()->exec(c,"UPDATE stock SET quantity=-1 WHERE id=1"));
   try(var ps=c.prepareStatement("SELECT COUNT(*) FROM stock WHERE category=?")){
    ps.setString(1,"A' OR '1'='1");try(var rs=ps.executeQuery()){assertTrue(rs.next());assertEquals(0,rs.getInt(1));}
   }
   assertEquals(5,qty(c,1));
  }
 }
 @Test void indexMetadataAndExplain()throws Exception{
  try(var c=lab();var st=c.createStatement()){
   var columns=new TreeMap<Integer,String>();
   try(var rs=st.executeQuery("SHOW INDEX FROM stock WHERE Key_name='idx_category_quantity'")){while(rs.next())columns.put(rs.getInt("Seq_in_index"),rs.getString("Column_name"));}
   assertEquals(List.of("category","quantity"),new ArrayList<>(columns.values()));
   try(var rs=st.executeQuery("EXPLAIN SELECT id FROM stock WHERE category='A' AND quantity>=1")){
    assertTrue(rs.next());assertTrue(Objects.toString(rs.getString("possible_keys"),"").contains("idx_category_quantity"));
   }
  }
 }
 @Test void rollbackAndSnapshots()throws Exception{
  try(var a=lab();var b=lab()){
   a.setAutoCommit(false);exec(a,"UPDATE stock SET quantity=3 WHERE id=1");assertEquals(3,qty(a,1));assertEquals(5,qty(b,1));a.rollback();assertEquals(5,qty(b,1));
   a.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);assertEquals(5,qty(a,1));exec(b,"UPDATE stock SET quantity=4 WHERE id=1");assertEquals(5,qty(a,1));a.commit();assertEquals(4,qty(a,1));a.commit();
   a.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);assertEquals(4,qty(a,1));exec(b,"UPDATE stock SET quantity=2 WHERE id=1");assertEquals(2,qty(a,1));a.rollback();
  }
 }
 @Test void lockTimeoutAndDeadlock()throws Exception{
  try(var a=lab();var b=lab()){
   a.setAutoCommit(false);b.setAutoCommit(false);
   try(var st=b.createStatement()){st.execute("SET SESSION innodb_lock_wait_timeout=1");}
   exec(a,"UPDATE stock SET quantity=4 WHERE id=1");
   SQLException wait=assertThrows(SQLException.class,()->exec(b,"UPDATE stock SET quantity=3 WHERE id=1"));
   assertEquals(1205,wait.getErrorCode());b.rollback();a.rollback();
   try(var st=b.createStatement()){st.execute("SET SESSION innodb_lock_wait_timeout=5");}
   exec(a,"UPDATE stock SET quantity=4 WHERE id=1");
   exec(b,"UPDATE stock SET quantity=4 WHERE id=2");
   try(var executor=Executors.newVirtualThreadPerTaskExecutor()){
    var f=executor.submit(()->deadlockSide(a,2));
    var g=executor.submit(()->deadlockSide(b,1));
    int x=f.get(10,TimeUnit.SECONDS),y=g.get(10,TimeUnit.SECONDS);
    assertTrue((x==1213&&y==0)||(x==0&&y==1213),"expected one deadlock victim: "+x+","+y);
   }
   assertEquals(5,qty(a,1));a.rollback();assertEquals(5,qty(b,2));b.rollback();
  }
 }
 private int deadlockSide(Connection c,long id)throws SQLException{
  try{exec(c,"UPDATE stock SET quantity=3 WHERE id="+id);return 0;}
  catch(SQLException e){return e.getErrorCode();}
  finally{c.rollback();}
 }
}
