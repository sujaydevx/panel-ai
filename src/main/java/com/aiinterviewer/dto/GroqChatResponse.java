package com.aiinterviewer.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Mapped from Groq's chat completion JSON response.
 * Ignores unknown fields for forward compatibility.
 *
 * Example partial JSON:
 * {
 *   "id": "chatcmpl-xxx",
 *   "model": "llama-3.3-70b-versatile",
 *   "choices": [{ "message": {"role":"assistant","content":"..."}, "finish_reason":"stop" }],
 *   "usage": { "prompt_tokens": 80, "completion_tokens": 120, "total_tokens": 200 }
 * }
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record GroqChatResponse(
        String id,
        String model,
        List<Choice> choices,
        Usage usage
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Choice(
            Message message,
            @JsonProperty("finish_reason") String finishReason
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Message(String role, String content) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Usage(
            @JsonProperty("prompt_tokens")     int promptTokens,
            @JsonProperty("completion_tokens") int completionTokens,
            @JsonProperty("total_tokens")      int totalTokens
    ) {}

    /** Convenience: extract the assistant's text from choices[0]. */
    public String firstChoiceContent() {
        if (choices == null || choices.isEmpty()) {
            throw new IllegalStateException("Groq response has no choices");
        }
        return choices.get(0).message().content();
    }
}
