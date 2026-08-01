package com.aiinterviewer.service;

import com.aiinterviewer.dto.GroqChatRequest;
import com.aiinterviewer.dto.GroqChatResponse;
import com.aiinterviewer.dto.GroqResult;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.util.List;

/**
 * Wrapper around the Groq chat completion API.
 *
 * Responsibilities:
 * - Build the HTTP request body and POST to /openai/v1/chat/completions
 * - Measure wall-clock latency for every call
 * - Record a Micrometer timer (groq.call.latency) for Prometheus export
 * - Retry on 429 Too Many Requests with exponential backoff (up to maxRetries)
 * - Return a clean GroqResult with content + all metadata
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GroqService {

    private static final String CHAT_ENDPOINT = "/openai/v1/chat/completions";

    private final WebClient groqWebClient;
    private final MeterRegistry meterRegistry;

    @Value("${groq.model-fast}")
    private String modelFast;

    @Value("${groq.model-smart}")
    private String modelSmart;

    @Value("${groq.max-retries:3}")
    private int maxRetries;

    @Value("${groq.retry-backoff-seconds:2}")
    private long retryBackoffSeconds;

    // =========================================================================
    // Public API
    // =========================================================================

    /**
     * Ask Groq using the "smart" model (llama-3.3-70b-versatile).
     * Use for: verdict generation, Hiring Manager questions, complex follow-ups.
     *
     * @param systemPrompt The agent's full persona + instruction prompt.
     * @param messages     Conversation history + the current user turn.
     * @return GroqResult with content, model, latency, and token counts.
     */
    public GroqResult askSmart(String systemPrompt, List<GroqChatRequest.Message> messages) {
        return ask(systemPrompt, messages, modelSmart, 512);
    }

    /**
     * Ask Groq using the "fast" model (llama-3.1-8b-instant).
     * Use for: routine questions from Technical/Behavioral agents in early rounds.
     *
     * @param systemPrompt The agent's full persona + instruction prompt.
     * @param messages     Conversation history + the current user turn.
     * @return GroqResult with content, model, latency, and token counts.
     */
    public GroqResult askFast(String systemPrompt, List<GroqChatRequest.Message> messages) {
        return ask(systemPrompt, messages, modelFast, 512);
    }

    /**
     * Transcribe an audio file using Groq's whisper-large-v3 model.
     *
     * @param audioData The raw audio bytes (e.g. webm/ogg from browser)
     * @param filename  The filename to send in the multipart request
     * @return The transcribed text
     */
    public String transcribeAudio(byte[] audioData, String filename) {
        MultipartBodyBuilder builder = new MultipartBodyBuilder();
        
        // We wrap the byte[] in a ByteArrayResource that overrides getFilename()
        // otherwise WebClient multipart won't set the filename attribute correctly
        builder.part("file", new ByteArrayResource(audioData) {
            @Override
            public String getFilename() {
                return filename;
            }
        });
        builder.part("model", "whisper-large-v3");

        log.debug("[Groq Audio] Transcribing {} bytes", audioData.length);

        com.aiinterviewer.dto.GroqAudioResponse response = groqWebClient
                .post()
                .uri("/openai/v1/audio/transcriptions")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(BodyInserters.fromMultipartData(builder.build()))
                .retrieve()
                .onStatus(
                        HttpStatusCode::isError,
                        clientResponse -> clientResponse.bodyToMono(String.class)
                                .flatMap(body -> Mono.error(
                                        new RuntimeException("Groq audio error: " + body)))
                )
                .bodyToMono(com.aiinterviewer.dto.GroqAudioResponse.class)
                .block();

        if (response == null || response.text() == null) {
            throw new IllegalStateException("Groq returned null transcription");
        }

        log.info("[Groq Audio] Transcribed successfully: '{}'", response.text());
        return response.text();
    }

    // =========================================================================
    // Extraction (JD / Resume)
    // =========================================================================

    public com.aiinterviewer.dto.ExtractedContextResponse extractContextFromText(String combinedText) {
        String prompt = """
                You are an expert technical recruiter. I will provide you with the text from a Job Description (JD) and/or a candidate's Resume.
                Extract the following details to configure a mock interview:
                1. role: the target job title (e.g., 'Backend Engineer', 'Product Manager')
                2. domain: the core tech stack or industry (e.g., 'Java/Spring', 'B2B SaaS')
                3. experienceLevel: infer one of these exactly: FRESHER, JUNIOR, MID, SENIOR, LEAD
                4. summary: a 1-sentence summary of the candidate's profile against the JD
                
                Return ONLY valid JSON in this exact format:
                {
                  "role": "...",
                  "domain": "...",
                  "experienceLevel": "...",
                  "summary": "..."
                }
                """;

        List<GroqChatRequest.Message> messages = List.of(
                GroqChatRequest.Message.user("Text to analyze:\n" + combinedText)
        );

        GroqResult result = askFast(prompt, messages);
        String content = result.content().trim();
        if (content.startsWith("```")) {
            content = content.replaceAll("```json", "").replaceAll("```", "").trim();
        }

        // Simple JSON extraction (we avoid importing Jackson if not strictly needed)
        String role = extractJsonField(content, "role");
        String domain = extractJsonField(content, "domain");
        String exp = extractJsonField(content, "experienceLevel");
        String summary = extractJsonField(content, "summary");

        return new com.aiinterviewer.dto.ExtractedContextResponse(
                role.isBlank() ? "Software Engineer" : role,
                domain.isBlank() ? "General" : domain,
                exp.isBlank() ? "MID" : exp,
                summary.isBlank() ? "Configured from uploaded documents." : summary
        );
    }

    private String extractJsonField(String json, String field) {
        String key = "\"" + field + "\"";
        int keyIdx = json.indexOf(key);
        if (keyIdx == -1) return "";
        int colonIdx = json.indexOf(":", keyIdx);
        if (colonIdx == -1) return "";
        String rest = json.substring(colonIdx + 1).trim();
        if (rest.startsWith("\"")) {
            int end = rest.indexOf("\"", 1);
            return rest.substring(1, end);
        } else {
            int end = rest.indexOf(",");
            if (end == -1) end = rest.indexOf("}");
            if (end == -1) end = rest.length();
            return rest.substring(0, end).trim();
        }
    }

    // =========================================================================
    // Internal
    // =========================================================================

    /**
     * Core HTTP call to Groq with latency measurement and retry.
     *
     * Why synchronous (.block())? The interview turn-sequencing is inherently
     * sequential — each agent's question depends on the candidate's previous
     * answer — so there's no benefit to async here. We use WebClient purely
     * for its retry/backoff and codec configuration, not for parallelism.
     */
    private GroqResult ask(
            String systemPrompt,
            List<GroqChatRequest.Message> userMessages,
            String model,
            int maxTokens
    ) {
        // Build the full message list: system prompt first, then conversation history
        List<GroqChatRequest.Message> allMessages = new java.util.ArrayList<>();
        allMessages.add(GroqChatRequest.Message.system(systemPrompt));
        allMessages.addAll(userMessages);

        GroqChatRequest requestBody = new GroqChatRequest(model, allMessages, 0.7, maxTokens);

        log.debug("[Groq] Calling model={} messages={}", model, allMessages.size());

        // Start wall-clock timer
        long startNs = System.nanoTime();

        // Micrometer sample for Prometheus histogram
        Timer.Sample sample = Timer.start(meterRegistry);

        GroqChatResponse response;
        try {
            response = groqWebClient
                    .post()
                    .uri(CHAT_ENDPOINT)
                    .bodyValue(requestBody)
                    .retrieve()
                    .onStatus(
                            status -> status == HttpStatus.TOO_MANY_REQUESTS,
                            clientResponse -> clientResponse.bodyToMono(String.class)
                                    .flatMap(body -> Mono.error(
                                            new WebClientResponseException(
                                                    429, "Too Many Requests", null,
                                                    body.getBytes(), null)))
                    )
                    .onStatus(
                            HttpStatusCode::is4xxClientError,
                            clientResponse -> clientResponse.bodyToMono(String.class)
                                    .flatMap(body -> Mono.error(
                                            new RuntimeException("Groq client error: " + body)))
                    )
                    .onStatus(
                            HttpStatusCode::is5xxServerError,
                            clientResponse -> clientResponse.bodyToMono(String.class)
                                    .flatMap(body -> Mono.error(
                                            new RuntimeException("Groq server error: " + body)))
                    )
                    .bodyToMono(GroqChatResponse.class)
                    .retryWhen(
                            Retry.backoff(maxRetries, Duration.ofSeconds(retryBackoffSeconds))
                                    .filter(throwable -> throwable instanceof WebClientResponseException ex
                                            && ex.getStatusCode() == HttpStatus.TOO_MANY_REQUESTS)
                                    .doBeforeRetry(signal -> log.warn(
                                            "[Groq] 429 Too Many Requests — retrying (attempt {})",
                                            signal.totalRetries() + 1))
                    )
                    .block();
        } finally {
            // Always record to Micrometer, even if the call failed
            sample.stop(meterRegistry.timer(
                    "groq.call.latency",
                    "model", model));
        }

        long latencyMs = (System.nanoTime() - startNs) / 1_000_000;

        if (response == null) {
            throw new IllegalStateException("Groq returned null response for model=" + model);
        }

        String content = response.firstChoiceContent();
        int promptTokens     = response.usage() != null ? response.usage().promptTokens()     : 0;
        int completionTokens = response.usage() != null ? response.usage().completionTokens() : 0;

        log.info("[Groq] model={} latency={}ms prompt_tokens={} completion_tokens={}",
                model, latencyMs, promptTokens, completionTokens);

        return new GroqResult(content, model, latencyMs, promptTokens, completionTokens);
    }
}
