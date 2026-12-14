package com.example.studycoach.workbench;

import com.example.studycoach.grader.DockerSandbox;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.Semaphore;

@RestController
@RequestMapping("/api/workbench")
public class WorkbenchController {
    private final WorkbenchCatalog catalog;
    private final DockerSandbox sandbox;
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final TransactionTemplate transaction;
    private final Semaphore grading = new Semaphore(1);
    private final WorkbenchCoachEvidence coachEvidence;
    public WorkbenchController(WorkbenchCatalog catalog, DockerSandbox sandbox, JdbcTemplate jdbc,
                               ObjectMapper mapper, TransactionTemplate transaction, WorkbenchCoachEvidence coachEvidence) {
        this.catalog=catalog; this.sandbox=sandbox; this.jdbc=jdbc; this.mapper=mapper; this.transaction=transaction; this.coachEvidence=coachEvidence;
    }
    @GetMapping("/catalog") public WorkbenchCatalog.Catalog catalog() { return catalog.publicCatalog(); }
    @GetMapping("/status") public Status status() {
        return new Status(sandbox.enabled(), "Java 21 · Docker 이미지 java-study-judge:0.6.0 필요. enabled는 설정값이며 Docker 상태 확인 결과가 아닙니다.");
    }
    @GetMapping("/progress") public List<String> progress() {
        return jdbc.queryForList("SELECT lesson_id FROM workbench_progress ORDER BY lesson_id", String.class);
    }
    @PutMapping("/progress/{lesson}") public void complete(@PathVariable String lesson) {
        catalog.requireLesson(lesson);
        jdbc.update("MERGE INTO workbench_progress(lesson_id) KEY(lesson_id) VALUES (?)", lesson);
    }
    @GetMapping("/drafts/{id}") public Draft draft(@PathVariable long id) {
        var task=catalog.task(id);
        var rows=jdbc.query("SELECT source_code, revision FROM workbench_drafts WHERE task_id=?",
                (rs,n)->new Draft(rs.getString(1),rs.getLong(2)),id);
        return rows.isEmpty()?new Draft(task.starter(),0):rows.getFirst();
    }
    @PutMapping("/drafts/{id}") public Draft save(@PathVariable long id, @Valid @RequestBody Save request) {
        catalog.task(id);
        if(request.revision()==0) {
            try { jdbc.update("INSERT INTO workbench_drafts(task_id,source_code,revision) VALUES (?,?,1)",id,request.code()); }
            catch(DuplicateKeyException ex) { throw conflict(); }
        } else if(jdbc.update("UPDATE workbench_drafts SET source_code=?,revision=revision+1,updated_at=CURRENT_TIMESTAMP WHERE task_id=? AND revision=?",
                request.code(),id,request.revision())!=1) throw conflict();
        return new Draft(request.code(),request.revision()+1);
    }
    private ResponseStatusException conflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT,"다른 탭에서 초안이 변경되었습니다. 현재 코드를 복사한 뒤 다시 불러오세요.");
    }
    @PostMapping("/tasks/{id}/run") public Result run(@PathVariable long id, @Valid @RequestBody Source request) {
        return evaluate(id,request.code(),false);
    }
    @PostMapping("/tasks/{id}/submit") public Result submit(@PathVariable long id, @Valid @RequestBody Source request) {
        return evaluate(id,request.code(),true);
    }
    private Result evaluate(long id,String source,boolean submit) {
        var task=catalog.task(id);
        if(source.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>5000)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"코드는 UTF-8 기준 5000바이트 이하여야 합니다.");
        if(!sandbox.enabled()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Docker 격리 채점이 꺼져 있습니다. 설정 안내를 확인하세요.");
        if(!grading.tryAcquire()) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"코딩 테스트가 진행 중입니다. 잠시 뒤 다시 시도하세요.");
        try {
            var tests=submit?catalog.suite(id):task.samples();
            var sampleOutputs = new java.util.ArrayList<String>();
            String sampleDiagnostic=null;
            OutputDifference difference=null;
            int passed=0;
            String feedback="모든 테스트 통과. 이 결과는 해당 테스트 범위에 한정되며 숙련도 판정은 아닙니다.";
            for(int i=0;i<tests.size();i++) {
                var test=tests.get(i);
                var result=sandbox.run(DockerSandbox.Kind.valueOf(task.language()),source,test.fixture(),test.input());
                if(result.exitCode()!=0) {
                    String output=result.output()==null?"실행 실패":result.output();
                    String excerpt=output.substring(0,Math.min(800,output.length()));
                    if(!submit && "JAVA".equals(task.language()) && result.exitCode()>0) sampleDiagnostic=excerpt;
                    feedback="테스트 "+(i+1)+" 실행 오류: "+excerpt; break;
                }
                // Public sample runs only. Keep the original output in the comparison.
                if (!submit && "JAVA".equals(task.language())) sampleOutputs.add(result.output());
                String actual=result.output().replace("\r\n","\n").strip();
                String expected=test.expected().strip();
                if(!actual.equals(expected)) {
                    if(!submit && "JAVA".equals(task.language())) difference=firstDifference(i+1,expected,actual);
                    feedback=submit?"테스트 "+(i+1)+" 불일치. 입력 경계값·중복·공백·집계 조건을 확인하세요.":
                            "예제 "+(i+1)+" 불일치\n예상: "+test.expected()+"\n실제: "+result.output().substring(0,Math.min(800,result.output().length()));
                    break;
                }
                passed++;
            }
            if(!submit) return new Result(null,id,passed,tests.size(),passed==tests.size(),feedback,false,
                    coachEvidence.issue(id,source,false,passed,tests.size(),feedback),List.copyOf(sampleOutputs),sampleDiagnostic,difference);
            String snapshot;
            try { snapshot=mapper.writeValueAsString(task); }
            catch(JsonProcessingException ex) { throw new IllegalStateException(ex); }
            final int count=passed;
            final String message=feedback;
            Long submissionId=transaction.execute(status->{
                var keys=new GeneratedKeyHolder();
                jdbc.update(connection->{
                    PreparedStatement ps=connection.prepareStatement("INSERT INTO workbench_submissions(task_id,task_snapshot,source_code,passed_tests,total_tests,feedback) VALUES (?,?,?,?,?,?)",new String[]{"ID"});
                    ps.setLong(1,id);ps.setString(2,snapshot);ps.setString(3,source);ps.setInt(4,count);ps.setInt(5,tests.size());ps.setString(6,message);return ps;
                },keys);
                LocalDate next=LocalDate.now().plusDays(count==tests.size()?2:1);
                var previous=jdbc.queryForList("SELECT due_date FROM workbench_reviews WHERE task_id=?",java.sql.Date.class,id);
                if(!previous.isEmpty() && previous.getFirst().toLocalDate().isAfter(LocalDate.now()))
                    next=next.isBefore(previous.getFirst().toLocalDate())?next:previous.getFirst().toLocalDate();
                jdbc.update("MERGE INTO workbench_reviews(task_id,due_date) KEY(task_id) VALUES (?,?)",id,java.sql.Date.valueOf(next));
                return keys.getKey().longValue();
            });
            return new Result(submissionId,id,passed,tests.size(),passed==tests.size(),feedback,true,
                    coachEvidence.issue(id,source,true,passed,tests.size(),feedback),List.of(),null,null);
        } finally { grading.release(); }
    }
    @GetMapping("/history") public List<History> history() {
        return jdbc.query("SELECT id,task_id,passed_tests,total_tests,created_at FROM workbench_submissions ORDER BY id DESC LIMIT 30",
                (rs,n)->new History(rs.getLong(1),rs.getLong(2),rs.getInt(3),rs.getInt(4),rs.getTimestamp(5).toLocalDateTime().toString()));
    }
    @GetMapping("/history/{id}") public Detail detail(@PathVariable long id) {
        var rows=jdbc.query("SELECT id,task_id,task_snapshot,source_code,passed_tests,total_tests,feedback,created_at FROM workbench_submissions WHERE id=?",
                (rs,n)->new Detail(rs.getLong(1),rs.getLong(2),rs.getString(3),rs.getString(4),rs.getInt(5),rs.getInt(6),rs.getString(7),rs.getTimestamp(8).toLocalDateTime().toString()),id);
        if(rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"제출 기록이 없습니다.");
        return rows.getFirst();
    }
    @GetMapping("/reviews") public List<Review> reviews() {
        return jdbc.query("SELECT task_id,due_date FROM workbench_reviews ORDER BY due_date,task_id",
                (rs,n)->new Review(rs.getLong(1),rs.getDate(2).toLocalDate().toString(),!rs.getDate(2).toLocalDate().isAfter(LocalDate.now())));
    }
    public record Source(@NotBlank @Size(max=5000) String code) {}
    public record Save(@NotNull @Size(max=5000) String code,@NotNull @Min(0) Long revision) {}
    public record Draft(String code,long revision) {}
    public record Status(boolean enabled,String requirement) {}
    public record Result(Long id,long taskId,int passedTests,int totalTests,boolean correct,String feedback,boolean saved,String coachEvidence,List<String> sampleOutputs,String sampleDiagnostic,OutputDifference sampleDifference) {}
    public record OutputDifference(int sample,int line,int column,Integer expectedCodePoint,Integer actualCodePoint) {}

    // Coordinates in the same normalized strings used for grading, counted by Unicode code point.
    static OutputDifference firstDifference(int sample,String expected,String actual) {
        int offset=0,line=1,column=1;
        while(offset<expected.length() && offset<actual.length()) {
            int cp=expected.codePointAt(offset);
            if(cp!=actual.codePointAt(offset)) break;
            if(cp=='\n'){line++;column=1;}else column++;
            offset+=Character.charCount(cp);
        }
        if(offset==expected.length() && offset==actual.length()) return null;
        return new OutputDifference(sample,line,column,
                offset<expected.length()?expected.codePointAt(offset):null,
                offset<actual.length()?actual.codePointAt(offset):null);
    }
    public record History(long id,long taskId,int passedTests,int totalTests,String createdAt) {}
    public record Detail(long id,long taskId,String taskSnapshot,String code,int passedTests,int totalTests,String feedback,String createdAt) {}
    public record Review(long taskId,String dueDate,boolean due) {}
}
