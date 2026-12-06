package com.example.studycoach.workbench;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="MYSQL_SMOKE",matches="true")
class MysqlLoadRealTest {
 private Connection open()throws SQLException{return MysqlCourseEngine.open("course_lab","course_operator","course-operator-local-only");}
 @Test void concurrentConditionalStockUpdates()throws Exception{
  int workers=16,per=100,initial=1000,total=workers*per;
  try(var c=open();var st=c.createStatement()){st.executeUpdate("DELETE FROM load_stock");st.executeUpdate("INSERT INTO load_stock VALUES(1,"+initial+")");}
  var start=new CountDownLatch(1);var ready=new CountDownLatch(workers);var success=new AtomicInteger();var rejected=new AtomicInteger();
  var times=new long[total];
  long elapsed;
  try(var pool=Executors.newFixedThreadPool(workers)){
   var futures=new ArrayList<Future<Void>>();
   for(int w=0;w<workers;w++){final int id=w;futures.add(pool.submit(()->{
    try(var c=open();var ps=c.prepareStatement("UPDATE load_stock SET quantity=quantity-1 WHERE id=1 AND quantity>0")){
     ready.countDown();if(!start.await(15,TimeUnit.SECONDS))throw new IllegalStateException("start timeout");
     for(int i=0;i<per;i++){long t=System.nanoTime();int n=ps.executeUpdate();times[id*per+i]=System.nanoTime()-t;if(n==1)success.incrementAndGet();else if(n==0)rejected.incrementAndGet();else throw new IllegalStateException("unexpected row count");}
    }return null;
   }));}
   if(!ready.await(15,TimeUnit.SECONDS)){start.countDown();fail("connections not ready");}
   long begin=System.nanoTime();start.countDown();
   for(var f:futures)f.get(45,TimeUnit.SECONDS);
   elapsed=System.nanoTime()-begin;
  }
  try(var c=open();var st=c.createStatement();var rs=st.executeQuery("SELECT quantity FROM load_stock WHERE id=1")){
   assertTrue(rs.next());assertEquals(0,rs.getInt(1));
  }
  assertEquals(initial,success.get());assertEquals(total-initial,rejected.get());
  Arrays.sort(times);
  String report="{\"schema\":\"mysql-stock-load-v1\",\"workers\":"+workers+",\"attempts\":"+total+",\"success\":"+success.get()+",\"rejected\":"+rejected.get()+",\"finalStock\":0,\"elapsedMs\":"+elapsed/1_000_000+",\"p50Micros\":"+times[(int)Math.ceil(total*.5)-1]/1000+",\"p95Micros\":"+times[(int)Math.ceil(total*.95)-1]/1000+",\"p99Micros\":"+times[(int)Math.ceil(total*.99)-1]/1000+"}";
  Files.createDirectories(Path.of("target/performance"));Files.writeString(Path.of("target/performance/mysql-stock.json"),report);System.out.println(report);
 }
}
