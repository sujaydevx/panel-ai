package com.aiinterviewer.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * An agent's final hire/no-hire decision after all interview rounds are complete.
 * One row per (interview, agent) pair — enforced by the unique constraint.
 */
@Entity
@Table(name = "verdicts",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_verdicts_interview_agent",
                        columnNames = {"interview_id", "agent_id"})
        },
        indexes = {
                @Index(name = "idx_verdicts_interview_id", columnList = "interview_id")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Verdict {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "interview_id", nullable = false)
    private Interview interview;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "agent_id", nullable = false)
    private Agent agent;

    /** The agent's decision: HIRE, NO_HIRE, or MAYBE. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VerdictDecision decision;

    /** Full written reasoning the agent provided to support its decision. */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String reasoning;

    /**
     * Optional confidence score from 0.00 to 1.00.
     * Parsed from the LLM's JSON response if the prompt requests it.
     */
    @Column(precision = 3, scale = 2)
    private BigDecimal confidenceScore;

    // -------------------------------------------------------------------------
    // Groq call metadata
    // -------------------------------------------------------------------------

    @Column(length = 100)
    private String groqModel;

    private Long latencyMs;
    private Integer promptTokens;
    private Integer completionTokens;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private OffsetDateTime createdAt;
}
