package com.example.studycoach.workbench;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import java.nio.file.Path;
import java.sql.*;
import static org.junit.jupiter.api.Assertions.*;

class CommerceEvolutionMigrationTest {
 @TempDir Path temp;

 @Test void oldFileDatabaseKeepsV3EvidenceAfterRepeatableV4SchemaUpgrade() throws Exception {
  String url="jdbc:h2:file:"+temp.resolve("legacy").toAbsolutePath();
  String prior="00000000-0000-0000-0000-000000000003";
  String next="00000000-0000-0000-0000-000000000004";
  try(var c=DriverManager.getConnection(url,"sa","")){
   ScriptUtils.executeSqlScript(c,new ClassPathResource("schema-commerce-evolution.sql"));
   insert(c,"commerce_evolution_attempts",prior,3,CommerceEvolutionRunner.REVISION,"MYSQL",18,null);
  }
  // Reopen the existing file, not a freshly initialized application database.
  try(var c=DriverManager.getConnection(url,"sa","")){
   for(int i=0;i<2;i++){
    ScriptUtils.executeSqlScript(c,new ClassPathResource("schema-commerce-evolution.sql"));
    ScriptUtils.executeSqlScript(c,new ClassPathResource("schema-commerce-evolution-v4.sql"));
   }
   assertRecord(c,prior,3,18,null);
   insert(c,"commerce_evolution_v4_attempts",next,4,CommerceEvolutionRunner.V4_REVISION,"H2",26,prior);
   assertThrows(SQLException.class,()->insert(c,"commerce_evolution_v4_attempts","invalid",4,CommerceEvolutionRunner.V4_REVISION,"H2",26,"missing"));
  }
  try(var c=DriverManager.getConnection(url,"sa","")){
   ScriptUtils.executeSqlScript(c,new ClassPathResource("schema-commerce-evolution-v4.sql"));
   assertRecord(c,prior,3,18,null);
   assertRecord(c,next,4,26,prior);
   try(var st=c.createStatement();var rows=st.executeQuery("SELECT COUNT(*) FROM commerce_evolution_all_attempts")){
    assertTrue(rows.next());assertEquals(2,rows.getInt(1));
   }
  }
 }

 private static void insert(Connection c,String table,String id,int stage,String revision,String engine,int total,String baseline)throws SQLException{
  try(var st=c.prepareStatement("INSERT INTO "+table+"(id,stage,revision,engine,result,passed,total,source_hash,baseline_id,source_json,case_json) VALUES(?,?,?,?,?,?,?,?,?,?,?)")){
   st.setString(1,id);st.setInt(2,stage);st.setString(3,revision);st.setString(4,engine);st.setString(5,"PASS");st.setInt(6,total);st.setInt(7,total);st.setString(8,"a".repeat(64));st.setString(9,baseline);st.setString(10,"{\"A.java\":\"class A {}\"}");st.setString(11,"[]");st.executeUpdate();
  }
 }
 private static void assertRecord(Connection c,String id,int stage,int total,String baseline)throws SQLException{
  try(var st=c.prepareStatement("SELECT stage,total,baseline_id,source_json FROM commerce_evolution_all_attempts WHERE id=?")){
   st.setString(1,id);
   try(var rows=st.executeQuery()){
    assertTrue(rows.next());assertEquals(stage,rows.getInt(1));assertEquals(total,rows.getInt(2));assertEquals(baseline,rows.getString(3));assertEquals("{\"A.java\":\"class A {}\"}",rows.getString(4));assertFalse(rows.next());
   }
  }
 }
}
