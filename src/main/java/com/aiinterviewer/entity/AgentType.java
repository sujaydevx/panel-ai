package com.aiinterviewer.entity;

/**
 * The type of AI interviewer agent.
 * Maps directly to the agent_type column in the agents table.
 */
public enum AgentType {
    /** Asks role-specific technical questions; follows up on depth of answer. */
    TECHNICAL,
    /** Asks about past experience, teamwork, conflict handling (HR-style). */
    BEHAVIORAL,
    /** Asks about motivation, culture fit, cross-cutting questions. Harder later in interview. */
    HIRING_MANAGER
}
