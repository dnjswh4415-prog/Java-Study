package com.example.studycoach.workbench;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Pattern;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Read-only summaries of saved full submissions. Never return compiler text or learner source. */
@RestController
public class JavaErrorReview {
    private final JdbcTemplate db;
    private final ObjectMapper mapper;
    private final Map<Long,WorkbenchCatalog.Task> tasks=new HashMap<>();
    private final Map<String,String> titles=new HashMap<>();

    public JavaErrorReview(JdbcTemplate db,ObjectMapper mapper,WorkbenchCatalog catalog){
        this.db=db;
        this.mapper=mapper;
        for(var t:catalog.publicCatalog().tasks())if("JAVA".equals(t.language()))tasks.put(t.id(),t);
        for(var lesson:catalog.publicCatalog().lessons())titles.put(lesson.id(),lesson.title());
    }

    enum Signal {
        NULL_VALUE("null-safe"), INDEX("deep-flow"), PARSE("parse-exception"), INPUT("deep-checked"),
        ARITHMETIC("deep-numbers"), CAPTURE("advanced-functional"), TYPES(null), SYMBOL(null), OUTPUT(null);
        final String lesson;
        Signal(String lesson){this.lesson=lesson;}
    }
    private static final Pattern COMPILER=Pattern.compile("^(?:/tmp/)?Main[.]java:[1-9][0-9]*: error: ([^\\r\\n]+)");
    private static final Pattern EXCEPTION=Pattern.compile("(?m)^Exception in thread \"[^\"\\r\\n]+\" ([a-zA-Z0-9.]+)(?=:|$)");
    private static final Pattern FRAME=Pattern.compile("(?m)^\\s*at [\\w.$<>]+[(]Main[.]java:[1-9][0-9]*[)]\\s*$");

    static Signal classify(int passed,String feedback){
        String prefix="테스트 "+(passed+1)+" ";
        if(feedback==null||!feedback.startsWith(prefix))return null;
        if(feedback.startsWith(prefix+"불일치."))return Signal.OUTPUT;
        String failure=prefix+"실행 오류: ";
        if(!feedback.startsWith(failure))return null;
        String diagnostic=feedback.substring(failure.length());
        var compiler=COMPILER.matcher(diagnostic);
        if(compiler.find()){
            String reason=compiler.group(1);
            if(reason.contains("effectively final"))return Signal.CAPTURE;
            if(reason.startsWith("incompatible types"))return Signal.TYPES;
            if(reason.startsWith("cannot find symbol"))return Signal.SYMBOL;
            return null;
        }
        var exception=EXCEPTION.matcher(diagnostic);
        if(!exception.find()||!FRAME.matcher(diagnostic).find(exception.end()))return null;
        return switch(exception.group(1)){
            case "java.lang.NullPointerException" -> Signal.NULL_VALUE;
            case "java.lang.IndexOutOfBoundsException","java.lang.ArrayIndexOutOfBoundsException",
                 "java.lang.StringIndexOutOfBoundsException" -> Signal.INDEX;
            case "java.lang.NumberFormatException" -> Signal.PARSE;
            case "java.util.NoSuchElementException" -> Signal.INPUT;
            case "java.lang.ArithmeticException" -> Signal.ARITHMETIC;
            default -> null;
        };
    }

    record Key(Signal signal,String lesson){}
    enum State {RETURNED, CURRENT, OTHER_FAILURE, PASSED}
    public record Exercise(long id,String title,int occurrences,State state){}
    public record Group(Signal signal,String lesson,String title,int occurrences,int days,
                        String lastSeen,List<Exercise> exercises){}
    public record Report(int submissions,int unclassified,List<Group> groups){}

    private static class History {
        int count,passesAtLastFailure;
        boolean returned;
        void failure(int passes){
            if(count>0&&passes>passesAtLastFailure)returned=true;
            count++;
            passesAtLastFailure=passes;
        }
    }
    private static class Bucket {
        final Map<Long,History> history=new HashMap<>();
        LocalDate lastSeen;
        int days,count;
        void add(long id,LocalDate date,int passes){
            history.computeIfAbsent(id,k->new History()).failure(passes);
            if(!date.equals(lastSeen))days++;
            lastSeen=date;
            count++;
        }
    }
    private static class TaskState {
        int passes;
        boolean passed;
        Signal latest;
    }

    private boolean current(WorkbenchCatalog.Task task,String snapshot){
        if(snapshot==null)return false;
        try{
            var saved=mapper.readTree(snapshot);
            return saved!=null && saved.path("id").isIntegralNumber() && saved.path("id").asLong()==task.id()
                    && task.revision().equals(saved.path("revision").asText())
                    && "JAVA".equals(saved.path("language").asText())
                    && task.lessonId().equals(saved.path("lessonId").asText());
        }catch(JsonProcessingException invalid){return false;}
    }

    @GetMapping("/api/workbench/insights/java-errors")
    @Transactional(readOnly=true)
    public ResponseEntity<Report> review(){
        var states=new HashMap<Long,TaskState>();
        var buckets=new LinkedHashMap<Key,Bucket>();
        int[] totals={0,0};
        db.query("""
            SELECT task_id,task_snapshot,passed_tests,total_tests,feedback,created_at
            FROM workbench_submissions ORDER BY created_at,id
            """,rs->{
            long id=rs.getLong("task_id");
            var task=tasks.get(id);
            int passed=rs.getInt("passed_tests"),total=rs.getInt("total_tests");
            if(task==null||total!=task.totalTests()||passed<0||passed>total
                    ||!current(task,rs.getString("task_snapshot")))return;
            totals[0]++;
            var state=states.computeIfAbsent(id,k->new TaskState());
            state.passed=passed==total;
            if(state.passed){state.passes++;state.latest=null;return;}
            var signal=classify(passed,rs.getString("feedback"));
            state.latest=signal;
            if(signal==null){totals[1]++;return;}
            var key=new Key(signal,signal.lesson==null?task.lessonId():signal.lesson);
            buckets.computeIfAbsent(key,k->new Bucket()).add(id,rs.getTimestamp("created_at").toLocalDateTime().toLocalDate(),state.passes);
        });
        var groups=new ArrayList<Group>();
        buckets.forEach((key,bucket)->{
            var exercises=new ArrayList<Exercise>();
            bucket.history.forEach((id,h)->{
                var state=states.get(id);
                State status=state.passed?State.PASSED:state.latest!=key.signal()?State.OTHER_FAILURE:
                        h.returned?State.RETURNED:State.CURRENT;
                exercises.add(new Exercise(id,tasks.get(id).title(),h.count,status));
            });
            exercises.sort(Comparator.comparing(Exercise::state).thenComparingLong(Exercise::id));
            groups.add(new Group(key.signal(),key.lesson(),titles.get(key.lesson()),bucket.count,
                    bucket.days,bucket.lastSeen.toString(),List.copyOf(exercises)));
        });
        groups.sort(Comparator.comparing((Group g)->g.exercises().getFirst().state())
                .thenComparing(Group::days,Comparator.reverseOrder())
                .thenComparing(Group::occurrences,Comparator.reverseOrder())
                .thenComparing(Group::lastSeen,Comparator.reverseOrder()));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new Report(totals[0],totals[1],groups));
    }
}
