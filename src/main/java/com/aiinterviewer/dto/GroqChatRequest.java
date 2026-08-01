package com.aiinterviewer.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Request body for Groq's chat completion endpoint.
 * Groq uses the same wire format as OpenAI: POST /openai/v1/chat/completions
 *
 * Example JSON:
 * {
 *   "model": "llama-3.3-70b-versatile",
 *   "messages": [
 *     {"role": "system", "content": "You are a technical interviewer..."},
 *     {"role": "user",   "content": "Candidate answered: ..."}
 *   ],
 *   "temperature": 0.7,
 *   "max_tokens": 512
 * }
 */
public record GroqChatRequest(
        String model,
        List<Message> messages,
        double temperature,
        @JsonProperty("max_tokens") int maxTokens
) {

    /**
     * A single message in the conversation.
     * role: "system" | "user" | "assistant"
     */
    public record Message(String role, String content) {

        public static Message system(String content) {
            return new Message("system", content);
        }

        public static Message user(String content) {
            return new Message("user", content);
        }

        public static Message assistant(String content) {
            return new Message("assistant", content);
        }
    }
}
