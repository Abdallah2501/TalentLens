package com.recrutement.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import java.util.List;
import java.util.Map;

@Component
public class ChatAiClient {
    private final RestClient client;
    public ChatAiClient(@Value("${app.ai.url}") String url, @Value("${app.chat.internal-token}") String token) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000); factory.setReadTimeout(90000);
        client = RestClient.builder().baseUrl(url).requestFactory(factory).defaultHeader("X-Internal-Token", token).build();
    }
    public JsonNode search(long companyId, String query, boolean publicOnly) {
        return client.post().uri("/documents/search")
            .body(Map.of("company_id", companyId, "query", query, "public_only", publicOnly))
            .retrieve().body(JsonNode.class);
    }
    public String generate(String question, String mode, List<Map<String,Object>> context, List<Map<String,Object>> history) {
        JsonNode result = client.post().uri("/chat/generate")
            .body(Map.of("question", question, "mode", mode, "context", context, "history", history))
            .retrieve().body(JsonNode.class);
        return result.path("answer").asText();
    }
}

