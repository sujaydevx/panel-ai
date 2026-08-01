package com.aiinterviewer.dto;

import java.util.UUID;

/**
 * Response for POST /api/v1/interview/start
 *
 * Contains the interview ID the client must store for subsequent calls,
 * plus the Technical agent's opening question with full metadata.
 */
public record StartInterviewResponse(
        UUID   interviewId,
        String agentName,
        String agentType,
        String openingQuestion,
        String groqModel,
        long   latencyMs,
        int    promptTokens,
        int    completionTokens
) {}
