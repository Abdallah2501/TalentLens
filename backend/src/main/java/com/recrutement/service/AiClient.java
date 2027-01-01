package com.recrutement.service;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.recrutement.dto.Dtos.ResumeIndexResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/** Client HTTP du service IA (FastAPI) : indexation du CV puis matching RAG. */
@Component
public class AiClient {

    private final RestClient client;

    public AiClient(@Value("${app.ai.url}") String baseUrl,
                    @Value("${app.chat.internal-token}") String token) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5_000);
        factory.setReadTimeout(180_000); // le premier appel charge le modèle d'embeddings
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory)
                .defaultHeader("X-Internal-Token", token).build();
    }

    public ResumeIndexResponse indexResume(long resumeId, String resumeHash, byte[] pdf, String filename) {
        MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
        parts.add("resume_id", String.valueOf(resumeId));
        parts.add("resume_hash", resumeHash);
        parts.add("file", new ByteArrayResource(pdf) {
            @Override
            public String getFilename() {
                return filename.toLowerCase().endsWith(".pdf") ? filename : "cv.pdf";
            }
        });
        return client.post()
                .uri("/index-resume")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(parts)
                .retrieve()
                .body(ResumeIndexResponse.class);
    }

    public ObjectNode match(long resumeId, String resumeHash, String title, String description, List<String> skills, double minYears) {
        Map<String, Object> body = Map.of(
                "resume_id", resumeId,
                "resume_hash", resumeHash,
                "job", Map.of(
                        "title", title,
                        "description", description,
                        "required_skills", skills,
                        "min_experience_years", minYears));
        return client.post()
                .uri("/match")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(ObjectNode.class);
    }
}
