package com.aiinterviewer.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Represents one agent's verdict for the API response.
 */
public record VerdictResponse(
        UUID verdictId,
        String agentName,
        String agentType,
        String decision,
        String reasoning,
        BigDecimal confidenceScore,
        String groqModel,
        Long latencyMs
) {}
