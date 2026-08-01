package com.aiinterviewer.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * One of the 3 AI interviewer personas in a session.
 * Seeded once when the interview starts; the system_prompt never changes mid-session.
 */
@Entity
@Table(name = "agents",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_agents_interview_type",
                        columnNames = {"interview_id", "agent_type"}),
                @UniqueConstraint(name = "uq_agents_interview_turn",
                        columnNames = {"interview_id", "turn_order"})
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Agent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "interview_id", nullable = false)
    private Interview interview;

    /** TECHNICAL | BEHAVIORAL | HIRING_MANAGER */
    @Enumerated(EnumType.STRING)
    @Column(name = "agent_type", nullable = false, length = 30)
    private AgentType agentType;

    /** Human-readable name displayed in the UI, e.g. "Alex (Technical Lead)". */
    @Column(nullable = false, length = 100)
    private String personaName;

    /**
     * Full system prompt injected as the LLM system message for every call
     * made by this agent. Contains role, domain, personality, and instructions.
     */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String systemPrompt;

    /**
     * 0 = Technical (speaks first), 1 = Behavioral, 2 = Hiring Manager.
     * Used by the turn-sequencing logic to determine who speaks next.
     */
    @Column(nullable = false)
    private int turnOrder;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private OffsetDateTime createdAt;
}
