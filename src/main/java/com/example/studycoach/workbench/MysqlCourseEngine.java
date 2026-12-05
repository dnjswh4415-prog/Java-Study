package com.example.studycoach.workbench;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import java.sql.*;
import java.util.*;
import java.util.concurrent.Semaphore;
import java.util.regex.Pattern;
import static org.springframework.http.HttpStatus.*;

/** Dedicated loopback disposable MySQL only. No connection to the learning H2 DB or production. */
@Component
public class MysqlCourseEngine {
    private final boolean enabled;
    private final Semaphore slots=new Semaphore(1);
    private static final Pattern START=Pattern.compile("(?is)^\\s*(SELECT|WITH)\\b");
    private static final Pattern FORBIDDEN=Pattern.compile("(?is)\\b(INTO|UPDATE|DELETE|INSERT|REPLACE|DROP|ALTER|CREATE|TRUNCATE|GRANT|REVOKE|CALL|SET|LOCK|UNLOCK|SLEEP|BENCHMARK|GET_LOCK|RELEASE_LOCK|RELEASE_ALL_LOCKS|LOAD_FILE|FOR|PROCEDURE|HANDLER)\\b|@|/\\*|--|#|\\\\|;");
    public MysqlCourseEngine(@Value("${coach.mysql-course.enabled:false}") boolean enabled){this.enabled=enabled;}
    public boolean enabled(){return enabled;}
    static String validate(String raw){
        String sql=raw==null?"":raw.strip();
        if(sql.endsWith(";"))sql=sql.substring(0,sql.length()-1).strip();
        if(sql.isBlank()||sql.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>5000||!START.matcher(sql).find()||FORBIDDEN.matcher(sql).find())
            throw new ResponseStatusException(BAD_REQUEST,"단일 SELECT 또는 WITH SELECT만 허용합니다. 주석, 잠금, 변수, 다중 문장은 허용하지 않습니다.");
        return sql;
    }
    static Connection open(String schema,String user,String password)throws SQLException{
        return DriverManager.getConnection("jdbc:mysql://127.0.0.1:33316/"+schema+"?sslMode=DISABLED&allowPublicKeyRetrieval=true&allowMultiQueries=false&allowLoadLocalInfile=false&connectTimeout=3000&socketTimeout=6000",user,password);
    }
    public List<List<String>> run(String raw,boolean second){
        String sql=validate(raw);
        if(!enabled)throw new ResponseStatusException(SERVICE_UNAVAILABLE,"MySQL 실습이 꺼져 있습니다.");
        if(!slots.tryAcquire())throw new ResponseStatusException(TOO_MANY_REQUESTS,"다른 MySQL 실행이 진행 중입니다.");
        String schema=second?"course_b":"course_a";
        try(Connection c=connect(schema)){
            c.setReadOnly(true);c.setAutoCommit(false);
            try(Statement st=c.createStatement()){
                st.setQueryTimeout(4);st.setMaxRows(101);
                try(ResultSet rs=st.executeQuery(sql)){
                    int cols=rs.getMetaData().getColumnCount();
                    if(cols>12)throw new ResponseStatusException(BAD_REQUEST,"결과 열 제한(12)을 초과했습니다.");
                    List<List<String>> rows=new ArrayList<>();
                    int length=0;
                    while(rs.next()){
                        if(rows.size()>=100)throw new ResponseStatusException(BAD_REQUEST,"결과 행 제한(100)을 초과했습니다.");
                        List<String> row=new ArrayList<>();
                        for(int i=1;i<=cols;i++){
                            String v=rs.getString(i);
                            length+=v==null?4:v.length();
                            if(length>8192)throw new ResponseStatusException(BAD_REQUEST,"결과 크기 제한을 초과했습니다.");
                            row.add(v);
                        }
                        rows.add(row);
                    }
                    return rows;
                }
            }finally{c.rollback();}
        }catch(SQLException e){
            String state=e.getSQLState();
            if(state!=null&&state.startsWith("08"))throw unavailable();
            throw new ResponseStatusException(UNPROCESSABLE_ENTITY,"MySQL 실행 오류 (코드 "+e.getErrorCode()+"). 문법, 테이블, 권한 및 시간 제한을 확인하세요.");
        }finally{slots.release();}
    }
    public Plan explain(String raw){
        String sql=validate(raw);
        if(!enabled)throw new ResponseStatusException(SERVICE_UNAVAILABLE,"MySQL 실습 비활성");
        if(!slots.tryAcquire())throw new ResponseStatusException(TOO_MANY_REQUESTS);
        try(Connection c=connect("course_a")){
            c.setReadOnly(true);
            try(Statement st=c.createStatement()){
                st.setQueryTimeout(4);
                try(ResultSet rs=st.executeQuery("EXPLAIN FORMAT=TRADITIONAL "+sql)){
                    var rows=new ArrayList<Map<String,String>>();
                    while(rs.next()){
                        if(rows.size()>=20)throw new ResponseStatusException(BAD_REQUEST,"실행 계획 행 제한");
                        var row=new LinkedHashMap<String,String>();
                        for(String field:List.of("id","select_type","table","type","possible_keys","key","key_len","ref","rows","filtered","Extra")){
                            String value=rs.getString(field);
                            if(value!=null&&value.length()>500)throw new ResponseStatusException(BAD_REQUEST,"실행 계획 값 제한");
                            row.put(field,value);
                        }
                        rows.add(row);
                    }
                    return new Plan("course_a",c.getMetaData().getDatabaseProductVersion(),rows);
                }
            }
        }catch(SQLException e){
            if(e.getSQLState()!=null&&e.getSQLState().startsWith("08"))throw unavailable();
            throw new ResponseStatusException(UNPROCESSABLE_ENTITY,"EXPLAIN 오류 (코드 "+e.getErrorCode()+")");
        }finally{slots.release();}
    }
    public record Plan(String dataset,String version,List<Map<String,String>> rows){}
    private Connection connect(String schema){
        try{return open(schema,schema,"course-reader-local-only");}
        catch(SQLException e){throw unavailable();}
    }
    private static ResponseStatusException unavailable(){return new ResponseStatusException(SERVICE_UNAVAILABLE,"전용 MySQL 컨테이너와 33316 포트를 확인하세요.");}
}
