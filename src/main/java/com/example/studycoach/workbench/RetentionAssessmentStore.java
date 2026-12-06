package com.example.studycoach.workbench;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.fasterxml.jackson.databind.ObjectMapper;
import static org.springframework.http.HttpStatus.*;
@Service
public class RetentionAssessmentStore {
 private final JdbcTemplate db;private final RetentionService retention;private final ObjectMapper mapper;
 public RetentionAssessmentStore(JdbcTemplate db,RetentionService retention,ObjectMapper mapper){this.db=db;this.retention=retention;this.mapper=mapper;}
 @Transactional public RetentionService.Session apply(String session,int position,String model,RetentionSemanticController.Assessment result)throws java.io.IOException{
  if(!java.util.Set.of("AGAIN","HARD").contains(result.verdict()))throw new ResponseStatusException(BAD_REQUEST,"AI 성공 또는 판정 보류는 자동 반영하지 않습니다.");
  String json=mapper.writeValueAsString(result);
  var s=retention.rateFromModel(session,position,result.verdict());
  db.update("INSERT INTO retention_ai_assessments(session_id,position,model,verdict,assessment_json) VALUES(?,?,?,?,?)",session,position,model,result.verdict(),json);
  return s;
 }
}
