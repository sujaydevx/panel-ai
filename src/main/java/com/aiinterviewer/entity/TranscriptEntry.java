package com.aiinterviewer.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * A single utterance in the interview — either an AGENT question or a CANDIDATE answer.
 * Stored in chronological order; used as context for every subsequent LLM call.
 *
 * For AGENT entries: agent_id is set, and groq_model/latency/token fields are populated.
 * For CANDIDATE entries: agent_id is null, and Groq fields are all null.
 */
@Entity
@Table(name = "transcript_entries",
        indexes = {
                @Index(name = "idx_transcript_interview_id", columnList = "interview_id"),
                @Index(name = "idx_transcript_round",        columnList = "interview_id,round_number"),
                @Index(name = "idx_transcript_created_at",   columnList = "interview_id,created_at")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TranscriptEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "interview_id", nullable = false)
    private Interview interview;

    /**
     * The agent who asked this question. Null when the speaker is the CANDIDATE.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "agent_id")
    private Agent agent;

    /** Which round of the interview this entry belongs to (0-indexed). */
    @Column(nullable = false)
    private int roundNumber;

    /** AGENT = LLM-generated question; CANDIDATE = human answer (typed or transcribed). */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Speaker speaker;

    /** The actual text of the question or answer. */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    // -------------------------------------------------------------------------
    // Groq call metadata — populated for AGENT entries only
    // -------------------------------------------------------------------------

    /** Which Groq model generated this response (e.g. "llama-3.3-70b-versatile"). */
    @Column(length = 100)
    private String groqModel;

    /** Wall-clock milliseconds for the Groq HTTP call. */
    private Long latencyMs;

    /** Input token count as reported by Groq's usage object. */
    private Integer promptTokens;

    /** Output token count as reported by Groq's usage object. */
    private Integer completionTokens;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    // -------------------------------------------------------------------------
    // Factory helpers
    // -------------------------------------------------------------------------

    /** Build a CANDIDATE transcript entry (no Groq metadata). */
    public static TranscriptEntry candidateEntry(Interview interview, int round, String content) {
        return TranscriptEntry.builder()
                .interview(interview)
                .roundNumber(round)
                .speaker(Speaker.CANDIDATE)
                .content(content)
                .build();
    }
}
