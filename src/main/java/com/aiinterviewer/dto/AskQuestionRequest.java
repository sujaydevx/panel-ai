package com.aiinterviewer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request body for POST /api/v1/interview/{id}/ask
 * Carries the candidate's answer to the most recent agent question.
 */
public record AskQuestionRequest(

        @NotBlank(message = "candidateAnswer must not be blank")
        @Size(max = 5000, message = "candidateAnswer must be at most 5000 characters")
        String candidateAnswer
) {}
