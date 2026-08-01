package com.aiinterviewer.dto;

/**
 * Response from POST /api/v1/extract-pdf-context
 * Contains context extracted from JD and/or resume PDFs.
 */
public record ExtractedContextResponse(
        String role,
        String domain,
        String experienceLevel,
        String summary   // brief summary of what was extracted, shown in UI
) {}
