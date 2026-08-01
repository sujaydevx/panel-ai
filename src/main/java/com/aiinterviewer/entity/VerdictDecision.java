package com.aiinterviewer.entity;

/**
 * The outcome of an agent's evaluation of the candidate.
 */
public enum VerdictDecision {
    /** Agent recommends hiring the candidate. */
    HIRE,
    /** Agent recommends not hiring. */
    NO_HIRE,
    /** Agent is on the fence — needs more information or defers to others. */
    MAYBE
}
