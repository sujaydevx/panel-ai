package com.aiinterviewer.controller;

import com.aiinterviewer.dto.AskQuestionRequest;
import com.aiinterviewer.dto.AskQuestionResponse;
import com.aiinterviewer.dto.StartInterviewRequest;
import com.aiinterviewer.dto.StartInterviewResponse;
import com.aiinterviewer.service.InterviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * REST controller for the interview flow.
 *
 * Endpoints (Steps 1–3 scope):
 * ┌─────────────────────────────────────┬──────────────────────────────────────┐
 * │ POST /api/v1/interview/start        │ Create interview, get opening question│
 * │ POST /api/v1/interview/{id}/ask     │ Submit answer, get next question      │
 * └─────────────────────────────────────┴──────────────────────────────────────┘
 *
 * GraphQL subscriptions (Step 5) will complement these REST endpoints.
 * They are NOT added here yet.
 */
import com.aiinterviewer.dto.ExtractedContextResponse;
import com.aiinterviewer.service.GroqService;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;

@Slf4j
@RestController
@RequestMapping("/api/v1/interview")
@RequiredArgsConstructor
public class InterviewController {

    private final InterviewService interviewService;
    private final GroqService groqService;

    // =========================================================================
    // POST /api/v1/interview/extract-context
    // =========================================================================

    /**
     * Accepts optional JD and Resume PDF files.
     * Extracts text using PDFBox and calls Groq to infer role, domain, and experienceLevel.
     */
    @PostMapping("/extract-context")
    public ResponseEntity<ExtractedContextResponse> extractContext(
            @RequestParam(value = "jdFile", required = false) MultipartFile jdFile,
            @RequestParam(value = "resumeFile", required = false) MultipartFile resumeFile
    ) {
        log.info("[API] POST /api/v1/interview/extract-context jd={} resume={}", 
                 jdFile != null, resumeFile != null);

        StringBuilder combinedText = new StringBuilder();

        if (jdFile != null && !jdFile.isEmpty()) {
            combinedText.append("--- JOB DESCRIPTION ---\n");
            combinedText.append(extractTextFromPdf(jdFile)).append("\n\n");
        }
        if (resumeFile != null && !resumeFile.isEmpty()) {
            combinedText.append("--- CANDIDATE RESUME ---\n");
            combinedText.append(extractTextFromPdf(resumeFile)).append("\n\n");
        }

        if (combinedText.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }

        ExtractedContextResponse response = groqService.extractContextFromText(combinedText.toString());
        return ResponseEntity.ok(response);
    }

    private String extractTextFromPdf(MultipartFile file) {
        try (PDDocument document = org.apache.pdfbox.Loader.loadPDF(file.getBytes())) {
            PDFTextStripper stripper = new PDFTextStripper();
            // Limit extraction to first 5 pages to save tokens and time
            stripper.setEndPage(5);
            return stripper.getText(document);
        } catch (IOException e) {
            log.warn("Failed to extract text from PDF: {}", file.getOriginalFilename(), e);
            return "";
        }
    }

    // =========================================================================
    // POST /api/v1/interview/start
    // =========================================================================

    /**
     * Starts a new mock interview session.
     *
     * Request body: { "role": "Backend Developer", "domain": "Java/Spring" }
     *
     * Response: interview ID + Technical agent's opening question + Groq metadata.
     * Store the interviewId — you'll need it for every subsequent /ask call.
     *
     * Example cURL:
     * curl -X POST localhost:8080/api/v1/interview/start \
     *      -H 'Content-Type: application/json' \
     *      -d '{"role":"Backend Developer","domain":"Java/Spring"}'
     */
    @PostMapping("/start")
    public ResponseEntity<StartInterviewResponse> startInterview(
            @Valid @RequestBody StartInterviewRequest request
    ) {
        log.info("[API] POST /api/v1/interview/start role={} domain={}", request.role(), request.domain());
        StartInterviewResponse response = interviewService.startInterview(request);
        return ResponseEntity.ok(response);
    }

    // =========================================================================
    // POST /api/v1/interview/{id}/ask
    // =========================================================================

    /**
     * Submits the candidate's answer and receives the next agent's question.
     *
     * Path variable: interviewId (UUID from /start response)
     * Request body: { "candidateAnswer": "I would use a B-tree index because..." }
     *
     * Response when interview is still in progress:
     *   { interviewCompleted: false, agentName: "Maya (HR & Culture)", question: "...", ... }
     *
     * Response when all rounds are done:
     *   { interviewCompleted: true, agentName: null, question: null, ... }
     *   → Front-end should then call GET /api/v1/interview/{id}/verdicts (added in Step 7)
     *
     * Example cURL:
     * curl -X POST localhost:8080/api/v1/interview/{id}/ask \
     *      -H 'Content-Type: application/json' \
     *      -d '{"candidateAnswer":"My approach would be to..."}'
     */
    @PostMapping("/{id}/ask")
    public ResponseEntity<AskQuestionResponse> submitAnswer(
            @PathVariable("id") UUID interviewId,
            @Valid @RequestBody AskQuestionRequest request
    ) {
        log.info("[API] POST /api/v1/interview/{}/ask", interviewId);
        AskQuestionResponse response = interviewService.submitAnswer(interviewId, request);
        return ResponseEntity.ok(response);
    }

    // =========================================================================
    // POST /api/v1/interview/{id}/ask-audio
    // =========================================================================

    /**
     * Accepts a voice recording (webm/ogg), transcribes it via Groq Whisper,
     * and submits the transcribed text as the candidate's answer.
     */
    @PostMapping("/{id}/ask-audio")
    public ResponseEntity<AskQuestionResponse> submitAudioAnswer(
            @PathVariable("id") UUID interviewId,
            @RequestParam("audio") MultipartFile audioFile
    ) throws IOException {
        log.info("[API] POST /api/v1/interview/{}/ask-audio (size={} bytes)", interviewId, audioFile.getSize());
        
        // 1. Transcribe the audio
        String transcribedText = groqService.transcribeAudio(audioFile.getBytes(), audioFile.getOriginalFilename());
        
        // 2. Submit the transcribed text to the existing interview logic
        AskQuestionRequest request = new AskQuestionRequest(transcribedText);
        AskQuestionResponse response = interviewService.submitAnswer(interviewId, request);
        
        // 3. We optionally could add the exact transcribed text to the response so the UI 
        // knows what Groq heard. But since the UI optimistically renders, we'll let it be.
        return ResponseEntity.ok(response);
    }

    // =========================================================================
    // GET /api/v1/interview/{id}/verdicts
    // =========================================================================

    /**
     * Generates (or returns cached) verdicts from all 3 agents.
     * Only callable once the interview is completed.
     */
    @GetMapping("/{id}/verdicts")
    public ResponseEntity<com.aiinterviewer.dto.VerdictsResponse> getVerdicts(
            @PathVariable("id") UUID interviewId
    ) {
        log.info("[API] GET /api/v1/interview/{}/verdicts", interviewId);
        com.aiinterviewer.dto.VerdictsResponse response = interviewService.generateAndGetVerdicts(interviewId);
        return ResponseEntity.ok(response);
    }
}
