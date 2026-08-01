package com.aiinterviewer.dto;

import java.util.UUID;

/**
 * Response for POST /api/v1/interview/{id}/ask
 *
 * After the candidate submits their answer, the next agent's question is generated
 * and returned here. If the interview is now complete (all rounds done), the
 * interviewCompleted flag is true and question/agent fields will be null.
 */
public record AskQuestionResponse(
        UUID    interviewId,
        int     roundNumber,
        boolean interviewCompleted,

        // Next agent's question — null when interviewCompleted = true
        String  agentName,
        String  agentType,
        String  question,
        String  groqModel,
        Long    latencyMs,
        Integer promptTokens,
        Integer completionTokens
) {}
