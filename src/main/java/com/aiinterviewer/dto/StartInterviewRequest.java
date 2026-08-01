package com.aiinterviewer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request body for POST /api/v1/interview/start
 *
 * experienceLevel calibrates question difficulty:
 * FRESHER, JUNIOR, MID, SENIOR, LEAD
 */
public record StartInterviewRequest(

        @NotBlank(message = "role must not be blank")
        @Size(max = 100, message = "role must be at most 100 characters")
        String role,

        @NotBlank(message = "domain must not be blank")
        @Size(max = 200, message = "domain must be at most 200 characters")
        String domain,

        // Optional — defaults to MID if absent
        String experienceLevel
) {
    // Canonical accessor with default
    public String experienceLevelOrDefault() {
        return (experienceLevel == null || experienceLevel.isBlank()) ? "MID" : experienceLevel.toUpperCase();
    }
}
