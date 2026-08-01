package com.aiinterviewer.dto;

import java.util.List;
import java.util.UUID;

/**
 * The full verdict board returned after interview completion.
 * Contains one verdict per agent and the overall panel consensus.
 */
public record VerdictsResponse(
        UUID interviewId,
        String role,
        String domain,
        String overallDecision,   // HIRE / NO_HIRE / MAYBE (majority vote)
        List<VerdictResponse> verdicts
) {}
