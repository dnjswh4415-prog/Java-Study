package com.example.studycoach.ai;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

import static org.springframework.http.HttpStatus.BAD_GATEWAY;

@Component
public class ClaudeGateway implements AgentGateway {
    private final RestClient client;
    private GlobalAiBudget budget;
    @org.springframework.beans.factory.annotation.Autowired void setBudget(GlobalAiBudget budget){this.budget=budget;}
    private final String apiKey;
    private final String model;

    public ClaudeGateway(@Value("${coach.ai.anthropic.api-key:}") String apiKey,
                         @Value("${coach.ai.anthropic.model:}") String model) {
        this.apiKey = apiKey.strip();
        this.model = model.strip();
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5_000);
        factory.setReadTimeout(35_000);
        this.client = RestClient.builder().baseUrl("https://api.anthropic.com")
                .requestFactory(factory).build();
    }

    public String model(){return model;}

    @Override public boolean ready() { return !apiKey.isBlank() && !model.isBlank(); }

    @Override public String respond(String instructions, String prompt) {return respondWithUsage(instructions,prompt).text();}
    public ModelReply respondWithUsage(String instructions,String prompt){
        if (!ready()) throw new ResponseStatusException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                "Claude 설정이 완료되지 않았습니다.");
        String ticket=null;ModelReply measured=null;
        try {
            if(budget!=null)ticket=budget.reserve("CLAUDE","CLOUD");
            JsonNode response = client.post().uri("/v1/messages")
                    .header("x-api-key", apiKey)
                    .header("anthropic-version", "2023-06-01")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request(model, instructions, prompt))
                    .retrieve().body(JsonNode.class);
            measured=ModelReply.cloud(parseResponse(response),response);return measured;
        } catch (RestClientException ex) {
            throw new ResponseStatusException(BAD_GATEWAY, "Claude 요청에 실패했습니다. 설정과 모델 사용 권한을 확인해 주세요.");
        } finally {if(budget!=null)budget.finish(ticket,measured);}
    }

    static Map<String, Object> request(String model, String instructions, String prompt) {
        return Map.of("model", model, "max_tokens", 900, "system", instructions,
                "messages", List.of(Map.of("role", "user", "content", prompt)));
    }

    static String parseResponse(JsonNode response) {
        if (response == null || !"end_turn".equals(response.path("stop_reason").asText())) {
            throw new ResponseStatusException(BAD_GATEWAY, "Claude 응답이 완료되지 않았습니다.");
        }
        StringBuilder output = new StringBuilder();
        for (JsonNode part : response.path("content")) {
            if ("text".equals(part.path("type").asText())) {
                if (!output.isEmpty()) output.append('\n');
                output.append(part.path("text").asText());
            }
        }
        if (output.isEmpty() || output.length() > 6000) {
            throw new ResponseStatusException(BAD_GATEWAY, "Claude 텍스트 응답을 사용할 수 없습니다.");
        }
        return output.toString().strip();
    }
}
