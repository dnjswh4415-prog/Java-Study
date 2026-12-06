package com.example.studycoach.workbench;
import com.fasterxml.jackson.databind.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.Semaphore;
import static org.springframework.http.HttpStatus.*;
@Component
public class LocalEmbeddingClient {
 private final boolean enabled;
 private com.example.studycoach.ai.GlobalAiBudget budget;
 @org.springframework.beans.factory.annotation.Autowired void setBudget(com.example.studycoach.ai.GlobalAiBudget budget){this.budget=budget;}
 private final ObjectMapper mapper;
 private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).followRedirects(HttpClient.Redirect.NEVER)
    .proxy(new java.net.ProxySelector(){public List<java.net.Proxy> select(URI u){return List.of(java.net.Proxy.NO_PROXY);}public void connectFailed(URI u,java.net.SocketAddress a,java.io.IOException e){}}).build();
 private final Semaphore slot=new Semaphore(1);
 public LocalEmbeddingClient(@Value("${coach.semantic-search.enabled:false}") boolean enabled,ObjectMapper mapper){this.enabled=enabled;this.mapper=mapper;}
 public boolean enabled(){return enabled;}
 public String model(){return "bge-m3:latest";}
 public List<double[]> vectors(List<String> inputs){
  if(!enabled)throw new ResponseStatusException(SERVICE_UNAVAILABLE,"로컬 임베딩이 꺼져 있습니다.");
  if(inputs.isEmpty()||inputs.size()>40||inputs.stream().anyMatch(s->s.length()>3000))throw new ResponseStatusException(BAD_REQUEST);
  if(!slot.tryAcquire())throw new ResponseStatusException(TOO_MANY_REQUESTS);
  String ticket=null;com.example.studycoach.ai.ModelReply measured=null;
  try{
   if(budget!=null)ticket=budget.reserve("BGE_M3","EMBEDDING");
   var req=HttpRequest.newBuilder(URI.create("http://127.0.0.1:11434/api/embed")).timeout(Duration.ofSeconds(90))
     .header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(Map.of("model",model(),"input",inputs,"truncate",false,"keep_alive",0)))).build();
   var response=http.send(req,HttpResponse.BodyHandlers.ofByteArray());
   if(response.statusCode()!=200||response.body().length>2_000_000)throw unavailable();
   var data=mapper.readTree(response.body());var vectors=parseVectors(data,inputs.size());measured=new com.example.studycoach.ai.ModelReply("",com.example.studycoach.ai.ModelReply.count(data.path("prompt_eval_count")),null);return vectors;
  }catch(java.io.IOException ex){throw unavailable();}
  catch(InterruptedException ex){Thread.currentThread().interrupt();throw unavailable();}
  finally{try{if(budget!=null)budget.finish(ticket,measured);}finally{slot.release();}}
 }
 static List<double[]> parseVectors(JsonNode response,int expected){
   var a=response.path("embeddings");
   if(!a.isArray()||a.size()!=expected)throw unavailable();
   var result=new ArrayList<double[]>();int width=-1;
   for(var row:a){
    if(!row.isArray()||row.size()<2||row.size()>4096||(width!=-1&&row.size()!=width))throw unavailable();
    width=row.size();double[] v=new double[width];double sum=0;
    for(int i=0;i<width;i++){if(!row.get(i).isNumber())throw unavailable();v[i]=row.get(i).asDouble();if(!Double.isFinite(v[i]))throw unavailable();sum+=v[i]*v[i];}
    if(!Double.isFinite(sum)||sum<=0)throw unavailable();
    double norm=Math.sqrt(sum);for(int i=0;i<width;i++)v[i]/=norm;result.add(v);
   }
   return result;
 }
 private static ResponseStatusException unavailable(){return new ResponseStatusException(SERVICE_UNAVAILABLE,"로컬 Ollama 임베딩 및 bge-m3 모델을 확인하세요.");}
}
