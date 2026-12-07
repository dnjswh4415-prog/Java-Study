package com.example.studycoach.ai;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

import static org.springframework.http.HttpStatus.BAD_GATEWAY;

@Component
public class OpenAiGateway implements AgentGateway {
    private final RestClient client;
    private GlobalAiBudget budget;
    @org.springframework.beans.factory.annotation.Autowired void setBudget(GlobalAiBudget budget){this.budget=budget;}
    private final String apiKey;
    private final String model;

    public OpenAiGateway(@Value("${coach.ai.openai.api-key:}") String apiKey,
                         @Value("${coach.ai.openai.model:}") String model) {
        this.apiKey = apiKey.strip();
        this.model = model.strip();
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5_000);
        factory.setReadTimeout(35_000);
        this.client = RestClient.builder().baseUrl("https://api.openai.com")
                .requestFactory(factory).build();
    }

    public String model(){return model;}

    @Override public boolean ready() { return !apiKey.isBlank() && !model.isBlank(); }

    @Override public String respond(String instructions, String prompt) {return respondWithUsage(instructions,prompt).text();}
    public ModelReply respondWithUsage(String instructions,String prompt){
        if (!ready()) throw new ResponseStatusException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                "GPT 설정이 완료되지 않았습니다.");
        String ticket=null;ModelReply measured=null;
        try {
            if(budget!=null)ticket=budget.reserve("GPT","CLOUD");
            JsonNode response = client.post().uri("/v1/responses")
                    .header("Authorization", "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request(model, instructions, prompt))
                    .retrieve().body(JsonNode.class);
            measured=ModelReply.cloud(parseResponse(response),response);return measured;
        } catch (RestClientException ex) {
            // Do not propagate HTTP bodies, provider errors, or credentials to the UI/log.
            throw new ResponseStatusException(BAD_GATEWAY, "GPT 요청에 실패했습니다. 설정과 모델 사용 권한을 확인해 주세요.");
        } finally {if(budget!=null)budget.finish(ticket,measured);}
    }

    static Map<String, Object> request(String model, String instructions, String prompt) {
        return Map.of("model", model, "instructions", instructions, "input", prompt,
                "max_output_tokens", 1200, "store", false);
    }

    static String parseResponse(JsonNode response) {
        if (response == null || !"completed".equals(response.path("status").asText())) {
            throw new ResponseStatusException(BAD_GATEWAY, "GPT 응답이 완료되지 않았습니다.");
        }
        StringBuilder output = new StringBuilder();
        for (JsonNode item : response.path("output")) {
            if (!"message".equals(item.path("type").asText())) continue;
            for (JsonNode part : item.path("content")) {
                if ("output_text".equals(part.path("type").asText())) {
                    if (!output.isEmpty()) output.append('\n');
                    output.append(part.path("text").asText());
                }
            }
        }
        if (output.isEmpty() || output.length() > 6000) {
            throw new ResponseStatusException(BAD_GATEWAY, "GPT 텍스트 응답을 사용할 수 없습니다.");
        }
        return output.toString().strip();
    }
}
