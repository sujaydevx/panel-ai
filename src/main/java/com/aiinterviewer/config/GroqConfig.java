package com.aiinterviewer.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Configures the WebClient bean used by GroqService to communicate
 * with the Groq API. Groq is OpenAI-compatible, so the same endpoint
 * pattern (/openai/v1/chat/completions) works with a Bearer token.
 */
@Configuration
public class GroqConfig {

    @Value("${groq.base-url}")
    private String baseUrl;

    @Value("${groq.api-key}")
    private String apiKey;

    /**
     * Pre-configured WebClient for Groq. Base URL and Authorization header
     * are set here once so GroqService doesn't need to handle auth at call-time.
     *
     * Max in-memory size set to 2MB to handle verbose LLM responses safely.
     */
    @Bean
    public WebClient groqWebClient() {
        return WebClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .defaultHeader("Content-Type", "application/json")
                .codecs(configurer -> configurer
                        .defaultCodecs()
                        .maxInMemorySize(2 * 1024 * 1024)) // 2 MB
                .build();
    }
}
