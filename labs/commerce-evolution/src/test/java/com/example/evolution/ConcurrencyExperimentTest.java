package com.example.evolution;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;

/** Separate opt-in experiment, never a learner contract or a production performance benchmark. */
@EnabledIfEnvironmentVariable(named="EVOLUTION_EXPERIMENTS",matches="true")
class ConcurrencyExperimentTest extends EvolutionContractSupport {
 @BeforeEach void setup()throws Exception{
  try(var c=dataSource.getConnection();var s=c.createStatement()){
   s.execute("DROP TABLE IF EXISTS evolution_concurrency_probe");
   s.execute("CREATE TABLE evolution_concurrency_probe(id INT PRIMARY KEY, amount INT NOT NULL, version_no INT NOT NULL)");
   s.executeUpdate("INSERT INTO evolution_concurrency_probe VALUES (1,0,0),(2,0,0)");
  }
 }
 @AfterEach void cleanup()throws Exception{
  try(var c=dataSource.getConnection();var s=c.createStatement()){s.execute("DROP TABLE IF EXISTS evolution_concurrency_probe");}
 }
 Connection tx(int isolation)throws SQLException{
  var c=dataSource.getConnection();
  try{
   try(var s=c.createStatement()){s.execute(MYSQL?"SET SESSION innodb_lock_wait_timeout=10":"SET LOCK_TIMEOUT 10000");}
   c.setTransactionIsolation(isolation);c.setAutoCommit(false);return c;
  }catch(SQLException e){c.close();throw e;}
 }
 static int value(Connection c,int id)throws SQLException{
  try(var s=c.prepareStatement("SELECT amount FROM evolution_concurrency_probe WHERE id=?")){s.setInt(1,id);try(var rs=s.executeQuery()){assertTrue(rs.next());return rs.getInt(1);}}
 }
 static int update(Connection c,int id)throws SQLException{
  try(var s=c.prepareStatement("UPDATE evolution_concurrency_probe SET amount=amount+1,version_no=version_no+1 WHERE id=?")){s.setInt(1,id);return s.executeUpdate();}
 }
 static int version(Connection c)throws SQLException{
  try(var s=c.createStatement();var rs=s.executeQuery("SELECT version_no FROM evolution_concurrency_probe WHERE id=1")){assertTrue(rs.next());return rs.getInt(1);}
 }
 static int cas(Connection c,int expected)throws SQLException{
  try(var s=c.prepareStatement("UPDATE evolution_concurrency_probe SET amount=amount+1,version_no=version_no+1 WHERE id=1 AND version_no=?")){s.setInt(1,expected);return s.executeUpdate();}
 }
 int read(int id)throws SQLException{try(var c=dataSource.getConnection()){return value(c,id);}}
 @Test void staleOptimisticVersionRejectsLostUpdate()throws Exception{
  int old;try(var c=dataSource.getConnection()){old=version(c);}
  try(var a=tx(Connection.TRANSACTION_READ_COMMITTED)){assertEquals(1,cas(a,old));a.commit();}
  try(var b=tx(Connection.TRANSACTION_READ_COMMITTED)){assertEquals(0,cas(b,old));b.rollback();}
  try(var c=tx(Connection.TRANSACTION_READ_COMMITTED)){assertEquals(1,cas(c,version(c)));c.commit();}
  assertEquals(2,read(1));
 }
 @Test void readCommittedAndRepeatableReadHaveDifferentSnapshots()throws Exception{
  for(int level:List.of(Connection.TRANSACTION_READ_COMMITTED,Connection.TRANSACTION_REPEATABLE_READ)){
   int before=read(1);
   try(var a=tx(level);var b=tx(Connection.TRANSACTION_READ_COMMITTED)){
    assertEquals(before,value(a,1));assertEquals(1,update(b,1));b.commit();
    int seen=value(a,1);
    assertEquals(level==Connection.TRANSACTION_READ_COMMITTED?before+1:before,seen);
    a.commit();
    System.out.printf("EXPERIMENT engine=%s isolation=%d first=%d second=%d%n",MYSQL?"MYSQL":"H2",level,before,seen);
   }
  }
 }
 @Test void deadlockVictimRollsBackAndRetriesWholeTransaction()throws Exception{
  var ready=new CyclicBarrier(2);
  try(var pool=Executors.newFixedThreadPool(2)){
   var a=pool.submit(()->opposite(1,2,ready));
   var b=pool.submit(()->opposite(2,1,ready));
   int victims=a.get(30,TimeUnit.SECONDS)+b.get(30,TimeUnit.SECONDS);
   assertEquals(1,victims,"expected a detected deadlock, not a lock timeout");
   assertEquals(2,read(1));assertEquals(2,read(2));
   System.out.printf("EXPERIMENT engine=%s deadlockVictims=%d finalRows=2,2%n",MYSQL?"MYSQL":"H2",victims);
  }
 }
 int opposite(int first,int second,CyclicBarrier barrier)throws Exception{
  try(var c=tx(Connection.TRANSACTION_READ_COMMITTED)){
   try{update(c,first);barrier.await(10,TimeUnit.SECONDS);update(c,second);c.commit();return 0;}
   catch(SQLException e){c.rollback();if(!"40001".equals(e.getSQLState()))throw e;}
   catch(Exception e){c.rollback();throw e;}
  }
  // Retry only the recognized serialization/deadlock failure in a fresh transaction.
  try(var retry=tx(Connection.TRANSACTION_READ_COMMITTED)){
   try{update(retry,1);update(retry,2);retry.commit();return 1;}catch(SQLException e){retry.rollback();throw e;}
  }
 }
 @Test void fixedWorkloadComparesOptimisticAndPessimisticWithoutSpeedAssertion()throws Exception{
  for(boolean optimistic:List.of(false,true)){
   try(var c=dataSource.getConnection();var s=c.createStatement()){s.executeUpdate("UPDATE evolution_concurrency_probe SET amount=0,version_no=0");}
   var retries=new AtomicInteger();var barrier=new CyclicBarrier(4);
   long begin=System.nanoTime();
   try(var pool=Executors.newFixedThreadPool(4)){
    var tasks=new ArrayList<Future<Void>>();
    for(int i=0;i<4;i++)tasks.add(pool.submit(()->{barrier.await(10,TimeUnit.SECONDS);for(int n=0;n<20;n++)increment(optimistic,retries);return null;}));
    for(var f:tasks)f.get(45,TimeUnit.SECONDS);
   }
   long nanos=System.nanoTime()-begin;
   assertEquals(80,read(1));
   System.out.printf(Locale.ROOT,"EXPERIMENT engine=%s mode=%s operations=80 retries=%d elapsedMs=%.3f opsPerSecond=%.3f%n",MYSQL?"MYSQL":"H2",optimistic?"CAS":"FOR_UPDATE",retries.get(),nanos/1e6,80e9/nanos);
  }
 }
 void increment(boolean optimistic,AtomicInteger retries)throws SQLException{
  for(int i=0;i<200;i++){
   try(var c=tx(Connection.TRANSACTION_READ_COMMITTED)){
    try{
     if(optimistic){
      int v=version(c);
      if(cas(c,v)==0){c.rollback();retries.incrementAndGet();continue;}
     }else{
      try(var s=c.createStatement();var rows=s.executeQuery("SELECT amount FROM evolution_concurrency_probe WHERE id=1 FOR UPDATE")){assertTrue(rows.next());}
      assertEquals(1,update(c,1));
     }
     c.commit();return;
    }catch(SQLException e){c.rollback();throw e;}
   }
  }
  throw new IllegalStateException("optimistic retry limit exceeded");
 }
}
