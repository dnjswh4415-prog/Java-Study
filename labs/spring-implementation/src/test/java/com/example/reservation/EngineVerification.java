package com.example.reservation;
import javax.sql.DataSource;
import static org.junit.jupiter.api.Assertions.*;
final class EngineVerification{
 private EngineVerification(){}
 static void require(DataSource source)throws Exception{
  String expected=System.getenv().getOrDefault("SPRINGLAB_EXPECTED_ENGINE","H2");
  try(var conn=source.getConnection()){
   var meta=conn.getMetaData();
   if("MYSQL".equals(expected)){
    assertEquals("MySQL",meta.getDatabaseProductName());
    assertTrue(meta.getDatabaseProductVersion().startsWith("8.4."),"expected MySQL 8.4");
   }else if("H2".equals(expected))assertEquals("H2",meta.getDatabaseProductName());
   else fail("unknown engine");
  }
 }
}
