package com.aiinterviewer.repository;

import com.aiinterviewer.entity.Speaker;
import com.aiinterviewer.entity.TranscriptEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface TranscriptEntryRepository extends JpaRepository<TranscriptEntry, UUID> {

    /** Full ordered transcript for an interview (used to build LLM context). */
    List<TranscriptEntry> findByInterviewIdOrderByCreatedAtAsc(UUID interviewId);

    /** All entries for a specific round. */
    List<TranscriptEntry> findByInterviewIdAndRoundNumberOrderByCreatedAtAsc(UUID interviewId, int roundNumber);

    /** Count of entries by speaker type — useful for turn-count tracking. */
    long countByInterviewIdAndSpeaker(UUID interviewId, Speaker speaker);
}
