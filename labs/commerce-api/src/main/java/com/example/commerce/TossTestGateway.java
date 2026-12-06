package com.example.commerce;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import static org.springframework.http.HttpStatus.*;
@Component
public class TossTestGateway {
 private final boolean enabled;private final String secret;private final RestClient client;
 public TossTestGateway(@Value("${LAB_TOSS_TEST_ENABLED:false}") boolean enabled,@Value("${TOSS_TEST_SECRET_KEY:}") String secret){
  this.enabled=enabled;this.secret=secret.strip();
  if(enabled&&!this.secret.matches("test_(?:g?sk)_[A-Za-z0-9_-]{8,200}"))throw new IllegalArgumentException("Only a Toss test secret key is accepted");
  var factory=new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build());
  factory.setReadTimeout(Duration.ofSeconds(15));
  client=RestClient.builder().baseUrl("https://api.tosspayments.com").requestFactory(factory).build();
 }
 public boolean enabled(){return enabled;}
 public Approval confirm(String order,String key,long amount){
  check();try{
   var data=client.post().uri("/v1/payments/confirm").headers(h->h.setBasicAuth(secret,""))
    .header("Idempotency-Key","lab-"+order).contentType(MediaType.APPLICATION_JSON)
    .body(Map.of("orderId",order,"paymentKey",key,"amount",amount)).retrieve().body(JsonNode.class);
   return parse(data);
  }catch(RestClientException e){throw unknown();}
 }
 public Approval cancel(String key,String providerOrder,String reason){
  check();try{
   return parse(client.post().uri("/v1/payments/{key}/cancel",key).headers(h->h.setBasicAuth(secret,""))
    .header("Idempotency-Key","refund-"+providerOrder).contentType(MediaType.APPLICATION_JSON)
    .body(Map.of("cancelReason",reason)).retrieve().body(JsonNode.class));
  }catch(RestClientException e){throw unknown();}
 }
 public Approval lookup(String key){
  check();try{return parse(client.get().uri("/v1/payments/{key}",key).headers(h->h.setBasicAuth(secret,"")).retrieve().body(JsonNode.class));}
  catch(RestClientException e){throw unknown();}
 }
 private void check(){if(!enabled)throw new ResponseStatusException(SERVICE_UNAVAILABLE,"PG 테스트 환경 미설정");}
 static Approval parse(JsonNode n){
  if(n==null||!n.path("orderId").isTextual()||!n.path("paymentKey").isTextual()||!n.path("totalAmount").isIntegralNumber()||!n.path("totalAmount").canConvertToLong()||!n.path("status").isTextual())throw unknown();
  return new Approval(n.path("orderId").asText(),n.path("paymentKey").asText(),n.path("totalAmount").asLong(),n.path("status").asText());
 }
 static ResponseStatusException unknown(){return new ResponseStatusException(SERVICE_UNAVAILABLE,"PG 결과 미확정. 같은 결제 식별자로 조회 후 정합성을 확인하세요.");}
 public record Approval(String orderId,String paymentKey,long amount,String status){}
}
