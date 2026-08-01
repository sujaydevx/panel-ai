package com.aiinterviewer.entity;

/**
 * Lifecycle status of an interview session.
 */
public enum InterviewStatus {
    /** Interview is active — rounds are still being conducted. */
    IN_PROGRESS,
    /** All rounds completed and all 3 verdicts have been generated. */
    COMPLETED,
    /** Candidate or system abandoned the session before completion. */
    ABANDONED
}
