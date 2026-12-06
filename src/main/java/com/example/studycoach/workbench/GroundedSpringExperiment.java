package com.example.studycoach.workbench;

import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.core.SpringVersion;
import java.util.Set;
import javax.sql.DataSource;

/** Dedicated in-memory H2 and private Spring context, never the learner database. */
final class GroundedSpringExperiment {
 static final Set<String> IDS=Set.of("S62-TX","S62-PROXY");
 private GroundedSpringExperiment(){}
 static GroundedExperiment.Result run(String id){
  if(!IDS.contains(id))throw new IllegalArgumentException("unsupported Spring experiment");
  String version=SpringVersion.getVersion();
  if(version==null||!version.startsWith("6.2."))
   return new GroundedExperiment.Result(id,Runtime.version().feature(),"UNVERIFIED","","","Spring Framework 6.2에서만 검증합니다. 실제: "+version);
  var db=new EmbeddedDatabaseBuilder().generateUniqueName(true).setType(EmbeddedDatabaseType.H2).build();
  try(var context=new AnnotationConfigApplicationContext()){
   var jdbc=new JdbcTemplate(db);
   jdbc.execute("CREATE TABLE sample (id INTEGER PRIMARY KEY)");
   context.register(TxConfig.class);
   context.registerBean("dataSource",DataSource.class,()->db);
   context.registerBean("transactionManager",DataSourceTransactionManager.class,()->new DataSourceTransactionManager(db));
   context.registerBean(Probe.class,()->new Probe(jdbc));
   context.refresh();
   Probe probe=context.getBean(Probe.class);
   if(id.equals("S62-PROXY")){
    String actual="external="+probe.active()+", self="+probe.self();
    return result(id,"external=true, self=false",actual,version,"기본 프록시 모드에서 외부 호출과 동일 객체 자기 호출의 트랜잭션 활성 상태를 비교합니다.");
   }
   boolean runtimeSeen=false,checkedSeen=false;
   try{probe.runtimeFailure();}catch(IllegalStateException e){if(!"fixed runtime".equals(e.getMessage()))throw e;runtimeSeen=true;}
   int runtimeRows=jdbc.queryForObject("SELECT COUNT(*) FROM sample",Integer.class);
   try{probe.checkedFailure();}catch(FixedChecked e){checkedSeen=true;}
   int checkedRows=jdbc.queryForObject("SELECT COUNT(*) FROM sample",Integer.class);
   String actual="runtimeException="+runtimeSeen+", runtimeRows="+runtimeRows+", checkedException="+checkedSeen+", checkedRows="+checkedRows;
   return result(id,"runtimeException=true, runtimeRows=0, checkedException=true, checkedRows=1",actual,version,"기본 롤백 규칙, 전파된 예외, 독립 H2 JDBC 사례입니다. MySQL/JPA/사용자 설정을 검증하지 않습니다.");
  }finally{db.shutdown();}
 }
 private static GroundedExperiment.Result result(String id,String expected,String actual,String version,String limits){
  return new GroundedExperiment.Result(id,Runtime.version().feature(),expected.equals(actual)?"PASS":"FAIL",expected,actual,"Spring "+version+" / 임시 H2 · "+limits);
 }
 // No @Configuration or component stereotype: registered only in the private context.
 @EnableTransactionManagement(proxyTargetClass=true)
 static class TxConfig {}
 public static class Probe{
  private final JdbcTemplate jdbc;
  Probe(JdbcTemplate jdbc){this.jdbc=jdbc;}
  @Transactional public boolean active(){return TransactionSynchronizationManager.isActualTransactionActive();}
  public boolean self(){return active();}
  @Transactional public void runtimeFailure(){jdbc.update("INSERT INTO sample VALUES (1)");throw new IllegalStateException("fixed runtime");}
  @Transactional public void checkedFailure()throws FixedChecked{jdbc.update("INSERT INTO sample VALUES (2)");throw new FixedChecked();}
 }
 static class FixedChecked extends Exception {}
}
