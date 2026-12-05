package com.example.studycoach.workbench;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class LearningInsightsService {
    private final JdbcTemplate jdbc;
    private final WorkbenchCatalog catalog;
    private final ObjectMapper mapper;
    private final UnifiedReviewService unified;
    private final RetentionService retention;

    public LearningInsightsService(JdbcTemplate jdbc, WorkbenchCatalog catalog, ObjectMapper mapper, UnifiedReviewService unified, RetentionService retention) {
        this.jdbc = jdbc;
        this.catalog = catalog;
        this.mapper = mapper;
        this.unified = unified;
        this.retention = retention;
    }

    // A matching learning target, not a claim that the two assessment methods are equivalent.
    private static final Map<String,String> LESSON_LINKS = Map.of(
            "string-value", "JAVA_EQUALS",
            "sql-having", "DB_HAVING"
    );
    private static final List<String> MODES = List.of("CODING", "RECALL", "DIAGNOSTIC", "PRACTICE","SPRING_PREDICTION","MYSQL_EXECUTION","RETENTION");
    private static final Map<String,String> LABELS = Map.of(
            "CODING", "코딩 제출", "RECALL", "인출 자기평가",
            "DIAGNOSTIC", "기초 진단", "PRACTICE", "객관식 연습", "SPRING_PREDICTION","Spring 예측 문제","MYSQL_EXECUTION","실제 MySQL 제출","RETENTION","장기 인출 자기평가");

    @Transactional(readOnly = true)
    public Dashboard dashboard() {
        LocalDateTime now = LocalDateTime.now();
        Map<String, Bucket> buckets = new LinkedHashMap<>();
        Map<Long, Bucket> practice = new HashMap<>(), recall = new HashMap<>(), tasks = new HashMap<>();
        // Existing curated practice-to-concept keys are preserved; untagged questions remain separate.
        jdbc.query("""
            SELECT q.id, q.topic_id, q.prompt, pt.concept_key, c.title, c.why_it_matters, c.practical_example
            FROM questions q JOIN question_meta m ON m.question_id=q.id AND m.track='PRACTICE'
            LEFT JOIN practice_concept_tags pt ON pt.question_id=q.id
            LEFT JOIN concept_cards c ON c.id=q.id AND c.practice_question_id=q.id
            ORDER BY q.id
            """, rs -> {
            long id = rs.getLong("id");
            String key = rs.getString("concept_key");
            if (key == null) key = "PRACTICE_" + id;
            String title = rs.getString("title");
            var b = new Bucket(key, domain(rs.getLong("topic_id")),
                    title == null ? rs.getString("prompt") : title);
            b.why = nonblank(rs.getString("why_it_matters"), "이 문제의 요구사항과 그 조건을 설명할 수 있어야 다른 문제에도 적용할 수 있습니다.");
            b.application = nonblank(rs.getString("practical_example"), "유사한 실무 코드에서 정상 입력과 경계 조건을 비교하세요.");
            b.practiceId = id;
            buckets.put(key, b);
            practice.put(id, b);
        });
        jdbc.query("SELECT id, topic_id, concept_key, title FROM recall_questions ORDER BY id", rs -> {
            String key = rs.getString("concept_key");
            var b = buckets.computeIfAbsent(key, k -> new Bucket(k, "OTHER", k));
            b.recallId = rs.getLong("id");
            b.title = rs.getString("title");
            b.domain = domain(rs.getLong("topic_id"));
            recall.put(b.recallId, b);
        });
        Map<String, WorkbenchCatalog.Lesson> lessons = new HashMap<>();
        for (var lesson : catalog.publicCatalog().lessons()) lessons.put(lesson.id(), lesson);
        for (var task : catalog.publicCatalog().tasks()) {
            var lesson = lessons.get(task.lessonId());
            if (lesson == null) continue;
            String key = LESSON_LINKS.getOrDefault(lesson.id(), "WB_" + lesson.id());
            var b = buckets.computeIfAbsent(key, k -> new Bucket(k,
                    task.language().equals("SQL") ? "DB" : "JAVA", lesson.title()));
            b.lessonId = lesson.id();
            b.taskId = task.id();
            b.revision = task.revision();
            if (b.why == null) b.why = lesson.summary();
            if (b.application == null) b.application = lesson.sections().stream()
                    .filter(s -> s.title().contains("실무") || s.title().contains("적용"))
                    .map(WorkbenchCatalog.Section::body).findFirst().orElse(lesson.pitfall());
            tasks.put(task.id(), b);
        }
        jdbc.query("SELECT lesson_id FROM workbench_progress", rs -> {
            String lessonId = rs.getString(1);
            buckets.values().stream().filter(b -> lessonId.equals(b.lessonId)).forEach(b -> b.read = true);
        });
        jdbc.query("""
            SELECT question_id, is_correct, created_at, observations FROM (
              SELECT a.question_id,a.is_correct,a.created_at,
                COUNT(*) OVER(PARTITION BY a.question_id) AS observations,
                ROW_NUMBER() OVER(PARTITION BY a.question_id ORDER BY a.created_at DESC,a.id DESC) AS rn
              FROM attempts a JOIN question_meta m ON m.question_id=a.question_id AND m.track='PRACTICE'
            ) ranked WHERE rn=1
            """, rs -> {
            var b = practice.get(rs.getLong("question_id"));
            if (b != null) b.signal("PRACTICE").add(rs.getLong("observations"),
                    rs.getBoolean("is_correct") ? "CORRECT" : "INCORRECT", at(rs, "created_at"));
        });
        jdbc.query("""
            SELECT concept_key, concept_title, topic_id, question_id, is_correct, completed_at, observations FROM (
              SELECT c.concept_key,c.concept_title,q.topic_id,d.question_id,d.is_correct,s.completed_at,
                COUNT(*) OVER(PARTITION BY c.concept_key,d.question_id) AS observations,
                ROW_NUMBER() OVER(PARTITION BY c.concept_key,d.question_id ORDER BY s.completed_at DESC,s.id DESC) AS rn
              FROM diagnostic_items d JOIN diagnostic_sessions s ON s.id=d.session_id
              JOIN diagnostic_item_concepts c ON c.session_id=d.session_id AND c.question_id=d.question_id
              JOIN questions q ON q.id=d.question_id
              WHERE s.completed_at IS NOT NULL AND d.is_correct IS NOT NULL
            ) ranked WHERE rn=1
            """, rs -> {
            String key=rs.getString("concept_key");
            var b=buckets.get(key);
            if(b==null) {
                b=new Bucket(key,domain(rs.getLong("topic_id")),rs.getString("concept_title"));
                buckets.put(key,b);
            }
            b.diagnostic = true;
            b.signal("DIAGNOSTIC").add(rs.getLong("observations"),
                    rs.getBoolean("is_correct") ? "CORRECT" : "INCORRECT",at(rs,"completed_at"));
        });
        jdbc.query("""
            SELECT question_id, self_rating, assessed_at, variant_key_snapshot, observations FROM (
              SELECT question_id,self_rating,assessed_at,variant_key_snapshot,
                COUNT(*) OVER(PARTITION BY question_id,COALESCE(variant_key_snapshot,'LEGACY_UNKNOWN')) AS observations,
                ROW_NUMBER() OVER(PARTITION BY question_id,COALESCE(variant_key_snapshot,'LEGACY_UNKNOWN') ORDER BY assessed_at DESC,id DESC) AS rn
              FROM recall_sessions WHERE assessed_at IS NOT NULL AND self_rating IS NOT NULL
            ) ranked WHERE rn=1
            """,rs -> {
            var b=recall.get(rs.getLong("question_id"));
            if(b!=null) {
                var signal=b.signal("RECALL");
                signal.add(rs.getLong("observations"),rs.getString("self_rating"),at(rs,"assessed_at"));
                if(rs.getString("variant_key_snapshot")==null) signal.unknownItems++;
            }
        });
        // Stream chronological submissions without selecting the source code or feedback.
        // Only the current task revision is comparable; old snapshots remain visible as activity.
        jdbc.query("""
            SELECT task_id,task_snapshot,passed_tests,total_tests,created_at
            FROM workbench_submissions ORDER BY created_at DESC,id DESC
            """,rs -> {
            var b=tasks.get(rs.getLong("task_id"));
            if(b==null) return;
            String revision;
            try { revision=mapper.readTree(rs.getString("task_snapshot")).path("revision").asText(); }
            catch(Exception invalid) { revision=""; }
            if(!Objects.equals(b.revision, revision)) { b.olderSubmissions++; return; }
            var s=b.signal("CODING");
            String outcome=rs.getInt("total_tests")>0 && rs.getInt("passed_tests")==rs.getInt("total_tests")
                    ? "PASS" : "NOT_PASS";
            if(s.events==0) s.add(1,outcome,at(rs,"created_at"));
            else s.events++;
        });
        jdbc.query("SELECT question_id,next_review_at FROM review_schedules WHERE next_review_at<=?", rs -> {
            var b=practice.get(rs.getLong(1)); if(b!=null) b.signal("PRACTICE").due=true;
        },now);
        jdbc.query("SELECT question_id,next_review_at FROM recall_review_schedules WHERE next_review_at<=?", rs -> {
            var b=recall.get(rs.getLong(1)); if(b!=null) b.signal("RECALL").due=true;
        },now);
        jdbc.query("SELECT task_id FROM workbench_reviews WHERE due_date<=?", rs -> {
            var b=tasks.get(rs.getLong(1)); if(b!=null) b.signal("CODING").due=true;
        },LocalDate.from(now));
        for(var record:unified.courseRecords()){
            var m=record.meta();var b=new Bucket("COURSE_"+m.course()+"_"+m.id(),m.course().equals("spring")?"SPRING":"DB",m.title());
            b.courseHref="#/"+m.course()+"/"+m.id();b.read=record.read();b.why=m.why();b.application=m.application();b.aiEra=m.aiEra();
            if(record.events()>0){var signal=b.signal(m.course().equals("spring")?"SPRING_PREDICTION":"MYSQL_EXECUTION");signal.add(record.events(),record.correct()?"PASS":"NOT_PASS",record.at());signal.due=!record.dueDate().isAfter(LocalDate.from(now));}
            buckets.put(b.key,b);
        }
        var retentionSchedules=retention.schedules();var retentionRatings=retention.latestRatings();
        for(var card:retention.cards()){
            var schedule=retentionSchedules.get(card.id());var rating=retentionRatings.get(card.id());if(schedule==null||rating==null)continue;
            String node=card.nodeId();String key=node.startsWith("s-")?"COURSE_spring_"+node.substring(2):node.startsWith("m-")?"COURSE_mysql_"+node.substring(2):LESSON_LINKS.getOrDefault(node,"WB_"+node);
            var b=buckets.get(key);if(b==null)continue;var signal=b.signal("RETENTION");signal.add(schedule.attempts(),rating.rating(),rating.at());signal.due|=!schedule.due().isAfter(now.toLocalDate());
        }
        var concepts=buckets.values().stream().map(this::summarize)
                .sorted(Comparator.comparingInt(Concept::priority).thenComparing(Concept::domain).thenComparing(Concept::key))
                .toList();
        var recommendations=concepts.stream().filter(c->c.priority()<4).limit(3)
                .map(c->new Recommendation(c.key(),c.title(),c.domain(),c.status(),c.next())).toList();
        var counts=new Counts(count("SELECT COUNT(*) FROM attempts a JOIN question_meta m ON m.question_id=a.question_id AND m.track='PRACTICE'"),
                count("SELECT COUNT(*) FROM diagnostic_items d JOIN diagnostic_sessions s ON s.id=d.session_id WHERE s.completed_at IS NOT NULL AND d.is_correct IS NOT NULL"),
                count("SELECT COUNT(*) FROM recall_sessions WHERE assessed_at IS NOT NULL AND self_rating IS NOT NULL"),
                count("SELECT COUNT(*) FROM workbench_submissions"),
                count("SELECT COUNT(*) FROM workbench_progress"),
                count("SELECT COUNT(*) FROM v1_tutor_messages"),
                count("SELECT COUNT(*) FROM java_course_tutor_messages"),
                count("SELECT COUNT(*) FROM local_ai_explanations"),
                count("SELECT COUNT(*) FROM code_submissions"));
        return new Dashboard(now.toString(),counts,concepts,recommendations);
    }

    private long count(String sql) { return jdbc.queryForObject(sql,Long.class); }
    private static LocalDateTime at(java.sql.ResultSet rs,String column) throws java.sql.SQLException {
        return rs.getTimestamp(column).toLocalDateTime();
    }
    private static String nonblank(String value,String fallback) {return value==null||value.isBlank()?fallback:value;}
    private static String domain(long id){return id==1?"JAVA":id==2?"SPRING":id==3?"DB":"OTHER";}
    private Concept summarize(Bucket b) {
        var modes=MODES.stream().filter(b.signals::containsKey).map(m->b.signals.get(m).view(m)).toList();
        var weakness=modes.stream().filter(m->m.unresolvedItems()>0).findFirst().orElse(null);
        var due=modes.stream().filter(Mode::due).findFirst().orElse(null);
        long evaluated=modes.stream().filter(m->m.events()>0).count();
        // Prioritize unresolved signals, then due schedules, then corroboration, then unobserved topics.
        int priority; String status; Next next;
        if(weakness!=null){
            priority=0; status="REVISIT";
            next=action(b,weakness.mode(),"최근 "+weakness.label()+"에서 다시 확인할 항목이 "+weakness.unresolvedItems()+"개 있습니다. 다른 방식의 성공으로 이 신호를 지우지 않습니다.");
        } else if(due!=null){
            priority=1; status="DUE";
            next=action(b,due.mode(),due.label()+" 복습 기한이 되었습니다. 자료를 보지 않고 먼저 시도하세요.");
        } else if(evaluated==0){
            priority=3; status="UNOBSERVED";
            next=first(b,"아직 평가된 기록이 없습니다. 읽기 표시만으로 이해도를 판단하지 않습니다.");
        } else if(evaluated==1){
            priority=2; status="ONE_MODE";
            String existing=modes.stream().filter(m->m.events()>0).findFirst().orElseThrow().mode();
            String another=(!existing.equals("CODING")&&b.taskId!=null)?"CODING":
                    (!existing.equals("RECALL")&&b.recallId!=null)?"RECALL":
                    (!existing.equals("PRACTICE")&&b.practiceId!=null)?"PRACTICE":existing;
            next=action(b,another,"현재 한 가지 학습 방식의 관찰만 있습니다. "+(another.equals(existing)?"새 입력과 반례로 다시 확인하세요.":"다른 방식으로 설명하거나 구현하여 확인하세요."));
        } else {
            priority=4;status="MULTIPLE_MODES";
            next=first(b,"여러 방식의 현재 관찰에서 다시 볼 신호가 없지만 숙련도나 실무 능력의 증명은 아닙니다.");
        }
        return new Concept(b.key,b.domain,b.title,b.read,b.olderSubmissions,modes,status,priority,next,
                nonblank(b.why,"개념을 자신의 말로 설명하고 적용 조건을 확인하세요."),
                nonblank(b.application,"실제 입력과 실패 조건을 바꾸어 동작을 검증하세요."),
                b.aiEra!=null?b.aiEra:b.domain.equals("DB")?"AI가 만든 SQL의 집계·NULL·제약 조건을 작은 데이터로 검증하세요. 현재 SQL 실습 엔진은 H2이며 MySQL 동작은 별도 확인이 필요합니다.":
                b.domain.equals("SPRING")?"AI가 만든 애너테이션과 계층 설계의 실제 동작을 통합 테스트와 프레임워크 문서로 확인하세요.":
                "AI가 생성한 코드의 전제와 경계값을 직접 설명하고, 작은 반례를 만들어 실행 결과를 비교하세요.");
    }
    private Next first(Bucket b,String reason){
        if(b.courseHref!=null)return new Next("전문 학습실에서 확인",b.courseHref,reason);
        if(b.lessonId!=null&&!b.read)return new Next("개념서 읽고 결과 예측하기","#/books/"+b.lessonId,reason);
        if(b.recallId!=null)return action(b,"RECALL",reason);
        if(b.taskId!=null)return action(b,"CODING",reason);
        return action(b,"PRACTICE",reason);
    }
    private Next action(Bucket b,String mode,String reason){
        if(mode.equals("RETENTION")){String node=b.courseHref!=null?b.courseHref.replace("#/spring/","s-").replace("#/mysql/","m-"):b.lessonId;if(node!=null)return new Next("장기 인출 다시 확인","#/retention/"+node,reason);}
        if(b.courseHref!=null)return new Next("전문 학습실에서 다시 검증",b.courseHref,reason);
        if(mode.equals("CODING")&&b.taskId!=null)return new Next("직접 구현하고 새 입력 검증","#/practice/"+b.taskId,reason);
        if(mode.equals("RECALL")&&b.recallId!=null)return new Next("선택지 없이 설명하기","/recall.html?questionId="+b.recallId,reason);
        if(b.practiceId!=null)return new Next("관련 객관식 문제 다시 풀기","/index.html?practice="+b.practiceId,reason);
        if(b.recallId!=null)return new Next("관련 개념 인출하기","/recall.html?questionId="+b.recallId,reason);
        return new Next("기초 진단 열기","/diagnostic.html",reason+" 진단은 특정 개념을 직접 선택하는 방식이 아닙니다.");
    }
    private static class Bucket{
        final String key; String domain,title,why,application,lessonId,revision,courseHref,aiEra;
        Long practiceId,recallId,taskId; boolean read,diagnostic; long olderSubmissions;
        final Map<String,Signal> signals=new HashMap<>();
        Bucket(String key,String domain,String title){this.key=key;this.domain=domain;this.title=title;}
        Signal signal(String mode){return signals.computeIfAbsent(mode,k->new Signal());}
    }
    private static class Signal{
        long events; int items,unresolved,unknownItems; boolean due;
        LocalDateTime latestAt; String latestOutcome;
        void add(long count,String outcome,LocalDateTime at){
            events+=count;items++;
            if(Set.of("INCORRECT","NOT_PASS","AGAIN","HARD").contains(outcome))unresolved++;
            if(latestAt==null||at.isAfter(latestAt)||(at.equals(latestAt)&&outcome.compareTo(latestOutcome)<0)){
                latestAt=at; latestOutcome=outcome;
            }
        }
        Mode view(String mode){return new Mode(mode,LABELS.get(mode),events,items,unresolved,unknownItems,due,latestOutcome,latestAt==null?null:latestAt.toString());}
    }
    public record Mode(String mode,String label,long events,int distinctItems,int unresolvedItems,int unknownItems,boolean due,String latestOutcome,String latestAt){}
    public record Next(String label,String href,String reason){}
    public record Concept(String key,String domain,String title,boolean read,long olderSubmissions,List<Mode> modes,
                          String status,int priority,Next next,String whyLearn,String application,String aiEra){}
    public record Recommendation(String key,String title,String domain,String status,Next next){}
    public record Counts(long practiceAttempts,long diagnosticItems,long recallAssessments,long codingSubmissions,long readingMarks,
                         long conceptAiQuestions,long courseAiQuestions,long attemptAiExplanations,long legacyCodingSubmissions){}
    public record Dashboard(String asOf,Counts counts,List<Concept> concepts,List<Recommendation> recommendations){}
}
