package com.aiinterviewer.repository;

import com.aiinterviewer.entity.Agent;
import com.aiinterviewer.entity.AgentType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AgentRepository extends JpaRepository<Agent, UUID> {

    /** All agents for an interview, ordered by turn (0, 1, 2). */
    List<Agent> findByInterviewIdOrderByTurnOrderAsc(UUID interviewId);

    /** Find a specific agent by interview + type. */
    Optional<Agent> findByInterviewIdAndAgentType(UUID interviewId, AgentType agentType);

    /** Find a specific agent by interview + turn order. */
    Optional<Agent> findByInterviewIdAndTurnOrder(UUID interviewId, int turnOrder);
}
