package com.aiinterviewer.repository;

import com.aiinterviewer.entity.Verdict;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface VerdictRepository extends JpaRepository<Verdict, UUID> {

    /** All verdicts for a completed interview. */
    List<Verdict> findByInterviewIdOrderByCreatedAtAsc(UUID interviewId);

    /** Check if all 3 agents have submitted verdicts. */
    long countByInterviewId(UUID interviewId);
}
