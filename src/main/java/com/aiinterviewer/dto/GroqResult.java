package com.aiinterviewer.dto;

/**
 * Internal result DTO returned by GroqService after a chat completion call.
 * Bundles the response text with all latency and token metadata in one object.
 * Not serialised to JSON — only used internally between service layers.
 */
public record GroqResult(
        /** The assistant's generated text. */
        String content,
        /** Which Groq model produced this response. */
        String model,
        /** Wall-clock milliseconds for the HTTP round-trip. */
        long latencyMs,
        /** Input tokens consumed (from Groq's usage object). */
        int promptTokens,
        /** Output tokens generated (from Groq's usage object). */
        int completionTokens
) {}
