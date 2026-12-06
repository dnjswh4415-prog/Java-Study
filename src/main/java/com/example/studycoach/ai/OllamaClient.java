package com.example.studycoach.ai;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.springframework.http.HttpStatus.BAD_GATEWAY;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;

/** Separate, strictly loopback-only client: never uses the paid provider gateways. */
@Component
public class OllamaClient {
    private final RestClient client;
    private GlobalAiBudget budget;
    @org.springframework.beans.factory.annotation.Autowired void setBudget(GlobalAiBudget budget){this.budget=budget;}
    private final boolean enabled;
    private final String model;
    private final AtomicBoolean busy = new AtomicBoolean(false);

    @Autowired
    public OllamaClient(@Value("${coach.local-ai.enabled:false}") boolean enabled,
                        @Value("${coach.local-ai.model:qwen3:4b}") String model) {
        var http = java.net.http.HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(2))
                .followRedirects(java.net.http.HttpClient.Redirect.NEVER)
                .proxy(new java.net.ProxySelector(){public java.util.List<java.net.Proxy> select(java.net.URI u){return java.util.List.of(java.net.Proxy.NO_PROXY);}public void connectFailed(java.net.URI u,java.net.SocketAddress a,java.io.IOException ex){}}).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(java.time.Duration.ofSeconds(120));
        this.client = RestClient.builder().baseUrl("http://127.0.0.1:11434")
                .requestFactory(factory).build();
        this.enabled = enabled;
        this.model = model.strip();
    }

    // Test-only constructor: mock request factory, without a listening HTTP server.
    OllamaClient(boolean enabled, String model, RestClient client) {
        this.enabled = enabled;
        this.model = model;
        this.client = client;
    }

    public boolean ready() {
        return enabled && model.matches("[a-zA-Z0-9][a-zA-Z0-9_.:/-]{0,79}") && !model.toLowerCase(java.util.Locale.ROOT).contains("cloud");
    }

    public String model() { return model; }

    public String explain(String system, String prompt) {
        return explain(system, prompt, false).text();
    }

    public String explainCourse(String system, String prompt) {
        return explainCourseWithUsage(system,prompt).text();
    }

    public ModelReply explainCourseWithUsage(String system,String prompt){return explain(system,prompt,true);}
    private ModelReply explain(String system, String prompt, boolean structured) {
        if (!ready()) {
            throw new ResponseStatusException(SERVICE_UNAVAILABLE, "로컬 AI가 꺼져 있거나 모델 설정이 올바르지 않습니다.");
        }
        if (!busy.compareAndSet(false, true)) {
            throw new ResponseStatusException(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS,
                    "로컬 모델이 다른 요청을 처리 중입니다.");
        }
        String ticket=null;ModelReply measured=null;
        try {
            if(budget!=null)ticket=budget.reserve("OLLAMA","LOCAL");
            Map<String, Object> request = new HashMap<>(Map.of(
                            "model", model,
                            "stream", false,
                            "think", false,
                            "keep_alive", "5m",
                            "options", Map.of("num_ctx", structured ? 8192 : 4096,
                                    "num_predict", structured ? 1500 : 600, "temperature", 0.3),
                            "messages", List.of(
                                    Map.of("role", "system", "content", system),
                                    Map.of("role", "user", "content", prompt))));
            if (structured) request.put("format", "json");
            JsonNode response = client.post().uri("/api/chat")
                    .contentType(MediaType.APPLICATION_JSON).body(request)
                    .retrieve().body(JsonNode.class);
            if (response == null || !response.path("done").asBoolean(false)
                    || (structured && "length".equals(response.path("done_reason").asText()))) {
                throw new ResponseStatusException(BAD_GATEWAY, "로컬 모델 응답이 완료되지 않았습니다.");
            }
            String text = response.path("message").path("content").asText("").strip();
            if (text.isEmpty() || text.length() > (structured ? 8500 : 4000)) {
                throw new ResponseStatusException(BAD_GATEWAY, "로컬 모델의 텍스트 응답을 사용할 수 없습니다.");
            }
            measured=new ModelReply(text,ModelReply.count(response.path("prompt_eval_count")),ModelReply.count(response.path("eval_count")));return measured;
        } catch (RestClientException ex) {
            // Never leak model server response bodies or any user-provided reasoning.
            throw new ResponseStatusException(SERVICE_UNAVAILABLE,
                    "Ollama 연결 또는 모델 호출에 실패했습니다. 실행 상태와 설치된 모델을 확인해 주세요.");
        } finally {
            try{if(budget!=null)budget.finish(ticket,measured);}finally{busy.set(false);}
        }
    }
}
