package com.example.studycoach.workbench;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

/** Fixed, bounded examples only. Never executes learner/model-supplied code. */
final class GroundedExperiment {
 static final Set<String> IDS=Set.of("UNIT-string-value","UNIT-deep-numbers","J21-STREAM","J21-OPTIONAL","J21-LIST","J21-EQUALS","UNIT-deep-resources","J21-FUTURE");
 private GroundedExperiment(){}
 static Result run(String id){
  if(!IDS.contains(id))throw new IllegalArgumentException("unsupported experiment");
  int javaVersion=Runtime.version().feature();
  if(javaVersion!=21)return new Result(id,javaVersion,"UNVERIFIED","","","Java 21에서만 검증하도록 제한합니다.");
  return switch(id){
   case "UNIT-string-value" -> {
    String a=new String("same"),b=new String("same");
    yield result(id,"equals=true, sameReference=false","equals="+a.equals(b)+", sameReference="+(a==b),"같은 문자열을 별도 생성한 경우만 확인합니다.");
   }
   case "UNIT-deep-numbers" -> {
    int n=50_000;
    long late=n*n,early=(long)n*n;
    yield result(id,"late=-1794967296, early=2500000000","late="+late+", early="+early,"고정된 두 int의 곱셈과 변환 시점만 비교합니다.");
   }
   case "J21-STREAM" -> {
    AtomicInteger calls=new AtomicInteger();
    var pipeline=List.of(1,2,3,4).stream().filter(n->{calls.incrementAndGet();return n%2==0;}).limit(1);
    int before=calls.get();var values=pipeline.toList();
    yield result(id,"before=0, after=2, values=[2]","before="+before+", after="+calls.get()+", values="+values,"순차 스트림의 고정 입력과 limit만 확인합니다. 병렬 처리량의 증거가 아닙니다.");
   }
   case "J21-OPTIONAL" -> {
    AtomicInteger calls=new AtomicInteger();
    String present=Optional.of("value").orElseGet(()->{calls.incrementAndGet();return "fallback";});
    int afterPresent=calls.get();
    String absent=Optional.<String>empty().orElseGet(()->{calls.incrementAndGet();return "fallback";});
    yield result(id,"present=value, calls=0, absent=fallback, total=1","present="+present+", calls="+afterPresent+", absent="+absent+", total="+calls.get(),"orElseGet 공급자의 호출 시점만 확인합니다.");
   }
   case "J21-LIST" -> {
    var element=new StringBuilder("a");var original=new ArrayList<>(List.of(element));var copy=List.copyOf(original);
    original.add(new StringBuilder("b"));element.append("!");
    boolean rejected=false;try{copy.add(new StringBuilder("c"));}catch(UnsupportedOperationException e){rejected=true;}
    yield result(id,"size=1, value=a!, addRejected=true","size="+copy.size()+", value="+copy.getFirst()+", addRejected="+rejected,"복사 목록의 구조와 공유된 가변 요소를 구분합니다.");
   }
   case "J21-EQUALS" -> {
    String a="Aa",b="BB";var map=new HashMap<String,Integer>();map.put(a,1);map.put(b,2);
    yield result(id,"sameHash=true, equals=false, size=2, values=1/2","sameHash="+(a.hashCode()==b.hashCode())+", equals="+a.equals(b)+", size="+map.size()+", values="+map.get(a)+"/"+map.get(b),"고정된 문자열 충돌 사례만 확인합니다. 일반 성능은 측정하지 않습니다.");
   }
   case "UNIT-deep-resources" -> {
    var closed=new ArrayList<String>();String observed="no exception";
    try(AutoCloseable a=()->{closed.add("a");throw new IllegalStateException("close-a");};
        AutoCloseable b=()->{closed.add("b");throw new IllegalStateException("close-b");}){
     throw new IllegalArgumentException("body");
    }catch(Exception e){observed="main="+e.getMessage()+", suppressed="+Arrays.stream(e.getSuppressed()).map(Throwable::getMessage).toList()+", closed="+closed;}
    yield result(id,"main=body, suppressed=[close-b, close-a], closed=[b, a]",observed,"본문과 두 close가 실패하는 고정 사례입니다.");
   }
   case "J21-FUTURE" -> {
    var left=new CompletableFuture<Integer>();var right=new CompletableFuture<Integer>();var sum=left.thenCombine(right,Integer::sum);
    left.complete(2);boolean early=sum.isDone();right.complete(3);
    var failed=CompletableFuture.completedFuture(2).thenCombine(CompletableFuture.<Integer>failedFuture(new IllegalStateException("fixed")),Integer::sum);
    yield result(id,"early=false, sum=5, failed=true","early="+early+", sum="+sum.join()+", failed="+failed.isCompletedExceptionally(),"직접 완료한 Future만 비교하며 스케줄링이나 성능은 측정하지 않습니다.");
   }
   default -> throw new IllegalArgumentException("unsupported experiment");
  };
 }
 private static Result result(String id,String expected,String actual,String limits){
  return new Result(id,Runtime.version().feature(),expected.equals(actual)?"PASS":"FAIL",expected,actual,limits);
 }
 record Result(String sourceId,int javaVersion,String status,String expected,String actual,String limits){}
}
