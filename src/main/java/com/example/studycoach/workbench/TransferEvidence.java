package com.example.studycoach.workbench;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;

/** Only current-version metadata enters this comparison. No learner source is read. */
final class TransferEvidence {
    record Attempt(String id, String challenge, String engine, String context,
                   int passed, int total, LocalDateTime at) {}
    public record Comparison(int attempts, int priorTraining, int priorOtherEngine, int latestPassed,
                             int latestTotal, String latestAt, boolean latestVerified, boolean comparable, List<String> fixed,
                             List<String> regressed, List<String> remaining) {}

    static Comparison compare(Attempt first, List<Attempt> ordered, Function<String,String> loadCases,
                              ObjectMapper mapper) {
        int training=0, other=0;
        var scoped=new ArrayList<Attempt>();
        for(var row:ordered) {
            if(!first.challenge().equals(row.challenge()))continue;
            if("PROGRESSIVE".equals(row.context())){
                if(row.at().isBefore(first.at()))training++;
            }else if("STANDALONE".equals(row.context())){
                if(row.engine().equals(first.engine()))scoped.add(row);
                else if(row.at().isBefore(first.at()))other++;
            }
        }
        var last=scoped.getLast();
        var checks=SpringProjectRunner.CHECKS.get(first.challenge());
        var before=statuses(first,checks,loadCases,mapper);
        var after=first.id().equals(last.id())?before:statuses(last,checks,loadCases,mapper);
        boolean comparable=scoped.size()>1 && !before.isEmpty() && !after.isEmpty();
        var fixed=new ArrayList<String>();
        var regressed=new ArrayList<String>();
        var remaining=new ArrayList<String>();
        for(var check:checks){
            if(after.isEmpty())break;
            boolean now=after.get(check.id());
            if(!now)remaining.add(check.label());
            if(!comparable)continue;
            boolean was=before.get(check.id());
            if(!was&&now)fixed.add(check.label());
            if(was&&!now)regressed.add(check.label());
        }
        return new Comparison(scoped.size(),training,other,last.passed(),last.total(),last.at().toString(),
                !after.isEmpty(),comparable,fixed,regressed,remaining);
    }

    private static Map<String,Boolean> statuses(Attempt attempt, List<SpringProjectRunner.Check> checks,
                                                 Function<String,String> load, ObjectMapper mapper) {
        if(attempt.total()!=checks.size())return Map.of();
        String json=load.apply(attempt.id());
        if(json==null||json.isBlank())return Map.of();
        try{
            var rows=mapper.readTree(json);
            if(!rows.isArray()||rows.size()!=checks.size())return Map.of();
            var statuses=new HashMap<String,Boolean>();
            for(var row:rows){
                String status=row.path("status").asText();
                String id=row.path("id").asText();
                if(!Set.of("PASS","FAIL","ERROR").contains(status)
                        || statuses.put(id,status.equals("PASS"))!=null)return Map.of();
            }
            if(checks.stream().anyMatch(c->!statuses.containsKey(c.id()))
                    ||statuses.values().stream().filter(Boolean::booleanValue).count()!=attempt.passed())return Map.of();
            return statuses;
        }catch(JsonProcessingException invalid){return Map.of();}
    }
}
