package com.example.studycoach.workbench;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;
import static org.springframework.http.HttpStatus.BAD_REQUEST;

@Component
public class GroundedLearningSearch {
 private final List<Card> cards;
 public GroundedLearningSearch(ObjectMapper mapper)throws IOException{
  try(var in=new ClassPathResource("grounded-learning/cards.json").getInputStream()){
   cards=List.copyOf(mapper.readValue(in,new TypeReference<List<Card>>(){}));
  }
  if(cards.stream().map(Card::id).distinct().count()!=cards.size())throw new IllegalStateException("duplicate evidence id");
  for(var c:cards)if(!Set.of("JAVA","SPRING","MYSQL","H2").contains(c.domain())||!c.url().startsWith(c.domain().equals("JAVA")?"https://docs.oracle.com/":c.domain().equals("SPRING")?"https://docs.spring.io/":c.domain().equals("H2")?"https://h2database.com/":"https://dev.mysql.com/doc/refman/8.4/"))throw new IllegalStateException("invalid evidence source");
 }
 public Search search(String domain,String query){
  if(!Set.of("JAVA","SPRING","MYSQL","H2").contains(domain)||query==null||query.isBlank()||query.length()>500)throw new ResponseStatusException(BAD_REQUEST);
  String q=normalize(query);
  if(outside(domain,q))return new Search("grounded-v4","OUT_OF_SCOPE",List.of(),"선택한 기술·버전의 범위를 벗어나는 표현입니다. 비교 질문은 분야를 나눠 확인하세요.");
  var hits=cards.stream().filter(c->c.domain().equals(domain)).map(c->new Hit(c,c.aliases().stream().filter(a->match(q,normalize(a))).mapToInt(a->Math.min(12,normalize(a).length()+2)).sum()))
   .filter(h->h.score()>0).sorted(Comparator.comparingInt(Hit::score).reversed().thenComparing(h->h.card().id())).limit(3).map(Hit::card).toList();
  return new Search("grounded-v4",hits.isEmpty()?"NO_MATCH":"MATCH",hits,hits.isEmpty()?"현재 등록된 공식 문서 요약에서 근거를 찾지 못했습니다. AI를 호출하지 않습니다.":"공식 문서에 연결된 편집 요약이며 전체 문서나 의미적 충분성의 증명은 아닙니다.");
 }
 public List<Card> domainCards(String domain){return cards.stream().filter(c->c.domain().equals(domain)).toList();}
 public Optional<Card> card(String id){return cards.stream().filter(c->c.id().equals(id)).findFirst();}
 private static String normalize(String s){return Normalizer.normalize(s,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replaceAll("\\s+"," ").strip();}
 private static boolean match(String q,String a){
  if(a.chars().anyMatch(c->c>=0xac00&&c<=0xd7a3))return q.contains(a);
  return Pattern.compile("(?<![a-z0-9_])"+Pattern.quote(a)+"(?![a-z0-9_])").matcher(q).find();
 }
 private static boolean outside(String d,String q){
  if(Pattern.compile("(?i)(?<![a-z])(python|javascript|postgresql|sqlite)(?![a-z0-9])|파이썬|자바스크립트|인덱스 펀드|주식 수익률").matcher(q).find())return true;
  if(!d.equals("H2")&&Pattern.compile("(?<![a-z0-9])h2(?![a-z0-9])").matcher(q).find())return true;
  if(!d.equals("MYSQL")&&Pattern.compile("(?<![a-z])mysql(?![a-z])").matcher(q).find())return true;
  if(!d.equals("SPRING")&&Pattern.compile("(?<![a-z])spring(?![a-z])|스프링").matcher(q).find())return true;
  if(d.equals("MYSQL")&&Pattern.compile("mysql\\s*(?:5\\.|8\\.0|9\\.)").matcher(q).find())return true;
  if(d.equals("JAVA")&&Pattern.compile("(?:java|jdk)\\s*(?:[89]|1[0-9]|2[02-9]|[3-9][0-9])(?:\\b|\\.)").matcher(q).find())return true;
  return d.equals("SPRING")&&Pattern.compile("spring(?: boot)?\\s*(?:[1245]\\.|6\\.[013-9])").matcher(q).find();
 }
 private record Hit(Card card,int score){}
 public record Card(String id,String domain,String version,String title,String url,String evidence,List<String> aliases,String practice,String checkedOn){}
 public record Search(String corpusVersion,String status,List<Card> sources,String notice){}
}
