package com.aiinterviewer.entity;

/**
 * Identifies who produced a transcript entry.
 */
public enum Speaker {
    /** An AI interviewer agent — content was generated via Groq LLM. */
    AGENT,
    /** The human candidate — content was typed or transcribed from voice. */
    CANDIDATE
}
