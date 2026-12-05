package com.example.studycoach.ai;
import com.fasterxml.jackson.databind.JsonNode;
/** Provider-reported counters; absence is unknown, never fabricated as zero. */
public record ModelReply(String text,Integer inputTokens,Integer outputTokens){
 public static Integer count(JsonNode value){return value!=null&&value.isIntegralNumber()&&value.canConvertToInt()&&value.asInt()>=0?value.asInt():null;}
 public static ModelReply cloud(String text,JsonNode response){var u=response.path("usage");return new ModelReply(text,count(u.path("input_tokens")),count(u.path("output_tokens")));}
}
