package com.recrutement.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

@Configuration
public class ProductionSecurityValidator {
    private static final String DEVELOPMENT_SECRET = "change-me-please-change-me-please-1234567890";

    @Bean
    ApplicationRunner validateJwtSecret(Environment environment,
            @Value("${app.jwt.secret}") String secret) {
        return args -> {
            boolean production = java.util.Arrays.asList(environment.getActiveProfiles()).contains("prod");
            if (production && (DEVELOPMENT_SECRET.equals(secret) || secret.length() < 32)) {
                throw new IllegalStateException("JWT_SECRET doit être personnalisé et contenir au moins 32 caractères en profil prod.");
            }
        };
    }
}
