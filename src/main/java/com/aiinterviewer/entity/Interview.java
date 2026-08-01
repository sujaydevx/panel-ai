package com.aiinterviewer.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Represents a single mock interview session.
 * One interview has exactly 3 agents, N transcript entries, and (when done) 3 verdicts.
 */
@Entity
@Table(name = "interviews")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Interview {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false)
    private UUID id;

    /** The job role being interviewed for, e.g. "Backend Developer". */
    @Column(nullable = false, length = 100)
    private String role;

    /** Specific domain/stack, e.g. "Java/Spring", "React", "ML". */
    @Column(nullable = false, length = 100)
    private String domain;

    /**
     * Lifecycle status of the interview.
     * IN_PROGRESS while ongoing; COMPLETED after all verdicts are generated.
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private InterviewStatus status = InterviewStatus.IN_PROGRESS;

    /** How many question rounds each agent gets before verdict generation. Default 4. */
    @Column(nullable = false)
    @Builder.Default
    private int roundsPerAgent = 4;

    /**
     * Global round counter. Incremented after each full cycle of all 3 agents.
     * When currentRound >= roundsPerAgent, verdict generation is triggered.
     */
    @Column(nullable = false)
    @Builder.Default
    private int currentRound = 0;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private OffsetDateTime updatedAt;

    // -------------------------------------------------------------------------
    // Relationships
    // -------------------------------------------------------------------------

    @OneToMany(mappedBy = "interview", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @OrderBy("turnOrder ASC")
    @Builder.Default
    private List<Agent> agents = new ArrayList<>();

    @OneToMany(mappedBy = "interview", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @OrderBy("createdAt ASC")
    @Builder.Default
    private List<TranscriptEntry> transcriptEntries = new ArrayList<>();

    @OneToMany(mappedBy = "interview", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @Builder.Default
    private List<Verdict> verdicts = new ArrayList<>();

    // -------------------------------------------------------------------------
    // Convenience helpers
    // -------------------------------------------------------------------------

    /** Advance the global round counter and mark COMPLETED if all rounds done. */
    public void advanceRound() {
        this.currentRound++;
        if (this.currentRound >= this.roundsPerAgent) {
            this.status = InterviewStatus.COMPLETED;
        }
    }

    public boolean isCompleted() {
        return this.status == InterviewStatus.COMPLETED;
    }

    /** Which agent index (0, 1, or 2) should speak next, based on turn tracking. */
    public int nextAgentTurnOrder(int completedTurnsThisRound) {
        return completedTurnsThisRound % 3;
    }
}
