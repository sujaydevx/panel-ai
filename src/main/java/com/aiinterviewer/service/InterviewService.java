package com.aiinterviewer.service;

import com.aiinterviewer.dto.*;
import com.aiinterviewer.entity.*;
import com.aiinterviewer.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Core business logic for the interview system.
 *
 * Responsibilities:
 * 1. startInterview: create Interview, seed 3 agents, call Technical agent for opening question
 * 2. submitAnswer: store candidate answer, determine next agent, generate next question
 * 3. Build per-agent system prompts tailored to role + domain
 * 4. Build conversation context (message list) from stored transcript
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class InterviewService {

    private final InterviewRepository  interviewRepository;
    private final AgentRepository      agentRepository;
    private final TranscriptEntryRepository transcriptEntryRepository;
    private final VerdictRepository    verdictRepository;
    private final GroqService          groqService;

    // =========================================================================
    // Public: Start Interview
    // =========================================================================

    /**
     * Creates a new interview session with 3 agents and returns the Technical
     * agent's opening question.
     *
     * Flow:
     * 1. Persist Interview entity
     * 2. Seed 3 Agent entities (system prompts baked in)
     * 3. Call Groq for Technical agent's opening question
     * 4. Persist opening question as TranscriptEntry
     * 5. Return metadata + question
     */
    public StartInterviewResponse startInterview(StartInterviewRequest request) {
        log.info("[Interview] Starting interview: role={} domain={}", request.role(), request.domain());

        // 1. Create interview
        Interview interview = Interview.builder()
                .role(request.role())
                .domain(request.domain())
                .roundsPerAgent(5)
                .currentRound(0)
                .build();
        interview = interviewRepository.save(interview);

        // 2. Seed 3 agents
        List<Agent> agents = seedAgents(interview, request.role(), request.domain(), request.experienceLevelOrDefault());
        Agent technicalAgent = agents.stream()
                .filter(a -> a.getAgentType() == AgentType.TECHNICAL)
                .findFirst()
                .orElseThrow();

        // 3. Call Groq: Technical agent's opening question
        //    Opening question: no prior transcript yet, just ask the agent to open
        String openingUserPrompt = String.format(
                "Begin the interview. The candidate is interviewing for the role of %s with a focus on %s. "
                + "Ask your opening question. Be direct and concise — one question only.",
                request.role(), request.domain()
        );

        List<GroqChatRequest.Message> messages = List.of(
                GroqChatRequest.Message.user(openingUserPrompt)
        );

        GroqResult result = groqService.askFast(technicalAgent.getSystemPrompt(), messages);
        log.info("[Interview] Opening question generated in {}ms", result.latencyMs());

        // 4. Store opening question as transcript entry
        TranscriptEntry entry = TranscriptEntry.builder()
                .interview(interview)
                .agent(technicalAgent)
                .roundNumber(0)
                .speaker(Speaker.AGENT)
                .content(result.content())
                .groqModel(result.model())
                .latencyMs(result.latencyMs())
                .promptTokens(result.promptTokens())
                .completionTokens(result.completionTokens())
                .build();
        transcriptEntryRepository.save(entry);

        return new StartInterviewResponse(
                interview.getId(),
                technicalAgent.getPersonaName(),
                technicalAgent.getAgentType().name(),
                result.content(),
                result.model(),
                result.latencyMs(),
                result.promptTokens(),
                result.completionTokens()
        );
    }

    // =========================================================================
    // Public: Submit Candidate Answer → Generate Next Question
    // =========================================================================

    /**
     * Processes the candidate's answer and generates the next agent's question.
     *
     * Turn-sequencing logic:
     * - Count total AGENT entries stored for this interview
     * - That count tells us which position in the round-robin is next
     * - agentIndex = agentEntryCount % 3  → 0=Technical, 1=Behavioral, 2=HiringManager
     * - When agentIndex wraps back to 0 after all 3 spoke: a full round is complete
     *
     * @param interviewId ID from startInterview response
     * @param request     Candidate's text answer
     * @return Next agent's question or a completion signal if all rounds done
     */
    public AskQuestionResponse submitAnswer(UUID interviewId, AskQuestionRequest request) {
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new IllegalArgumentException("Interview not found: " + interviewId));

        if (interview.isCompleted()) {
            throw new IllegalStateException("Interview " + interviewId + " is already completed.");
        }

        // Count how many AGENT entries have been stored (= turns the agents have had)
        long agentTurnCount = transcriptEntryRepository
                .countByInterviewIdAndSpeaker(interviewId, Speaker.AGENT);

        // Determine current progress
        int currentRound = (int) agentTurnCount;

        // 1. Store candidate's answer
        TranscriptEntry candidateEntry = TranscriptEntry.candidateEntry(
                interview, currentRound, request.candidateAnswer());
        transcriptEntryRepository.save(candidateEntry);

        log.info("[Interview] Candidate answer stored, agentTurnCount={}, currentRound={}",
                agentTurnCount, currentRound);

        // 2. Check if all rounds are done (after this answer, should we generate verdicts?)
        //    All rounds done = each agent has had roundsPerAgent turns
        if (agentTurnCount >= (long) interview.getRoundsPerAgent() * 3) {
            log.info("[Interview] All rounds complete for interview={}", interviewId);
            interview.setStatus(InterviewStatus.COMPLETED);
            interviewRepository.save(interview);
            return new AskQuestionResponse(
                    interviewId, currentRound, true,
                    null, null, null, null, null, null, null
            );
        }

        // 3. Determine which agent speaks next (5 questions per agent block)
        int nextAgentIndex = (int) ((agentTurnCount / 5) % 3);
        Agent nextAgent = agentRepository
                .findByInterviewIdAndTurnOrder(interviewId, nextAgentIndex)
                .orElseThrow(() -> new IllegalStateException(
                        "No agent with turnOrder=" + nextAgentIndex + " for interview=" + interviewId));

        // 4. Build conversation context from full transcript
        List<GroqChatRequest.Message> messages = buildContextMessages(interviewId, nextAgent);

        // 5. Choose model: smart for Hiring Manager or round >= 2, fast otherwise
        boolean useSmartModel = nextAgent.getAgentType() == AgentType.HIRING_MANAGER
                || currentRound >= 2;

        GroqResult result = useSmartModel
                ? groqService.askSmart(nextAgent.getSystemPrompt(), messages)
                : groqService.askFast(nextAgent.getSystemPrompt(), messages);

        log.info("[Interview] Agent={} question generated in {}ms (model={})",
                nextAgent.getPersonaName(), result.latencyMs(), result.model());

        // 6. Store agent question as transcript entry
        int nextRound = currentRound + 1;
        TranscriptEntry agentEntry = TranscriptEntry.builder()
                .interview(interview)
                .agent(nextAgent)
                .roundNumber(nextRound)
                .speaker(Speaker.AGENT)
                .content(result.content())
                .groqModel(result.model())
                .latencyMs(result.latencyMs())
                .promptTokens(result.promptTokens())
                .completionTokens(result.completionTokens())
                .build();
        transcriptEntryRepository.save(agentEntry);

        return new AskQuestionResponse(
                interviewId,
                nextRound,
                false,
                nextAgent.getPersonaName(),
                nextAgent.getAgentType().name(),
                result.content(),
                result.model(),
                result.latencyMs(),
                result.promptTokens(),
                result.completionTokens()
        );
    }

    // =========================================================================
    // Public: Generate Verdicts (called after interview completes)
    // =========================================================================

    /**
     * Triggers all 3 agents to evaluate the full transcript and produce
     * a HIRE / NO_HIRE / MAYBE verdict with written reasoning.
     *
     * Idempotent: if verdicts already exist, return them without re-generating.
     */
    public VerdictsResponse generateAndGetVerdicts(UUID interviewId) {
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new IllegalArgumentException("Interview not found: " + interviewId));

        // Return cached verdicts if they already exist
        List<Verdict> existing = verdictRepository.findByInterviewIdOrderByCreatedAtAsc(interviewId);
        if (!existing.isEmpty()) {
            return buildVerdictsResponse(interview, existing);
        }

        // Must be completed to generate verdicts
        if (!interview.isCompleted()) {
            throw new IllegalStateException("Interview " + interviewId + " is not yet completed.");
        }

        List<Agent> agents = agentRepository.findByInterviewIdOrderByTurnOrderAsc(interviewId);
        List<TranscriptEntry> fullTranscript =
                transcriptEntryRepository.findByInterviewIdOrderByCreatedAtAsc(interviewId);

        // Build a readable text summary of the full conversation
        StringBuilder transcriptText = new StringBuilder();
        for (TranscriptEntry entry : fullTranscript) {
            if (entry.getSpeaker() == Speaker.CANDIDATE) {
                transcriptText.append("CANDIDATE: ").append(entry.getContent()).append("\n\n");
            } else {
                String name = entry.getAgent() != null ? entry.getAgent().getPersonaName() : "Interviewer";
                transcriptText.append(name).append(": ").append(entry.getContent()).append("\n\n");
            }
        }

        List<Verdict> verdicts = new ArrayList<>();
        for (Agent agent : agents) {
            String verdictPrompt = String.format("""
                    You have just completed a mock interview panel for the role of %s (domain: %s).
                    
                    Here is the complete interview transcript:
                    ---
                    %s
                    ---
                    
                    Based on this transcript, provide your evaluation of the candidate. You MUST respond in the following exact JSON format and nothing else:
                    {
                      "decision": "HIRE" | "NO_HIRE" | "MAYBE",
                      "confidence": 0.0-1.0,
                      "reasoning": "2-4 sentences explaining your decision, referencing specific things the candidate said or did."
                    }
                    """,
                    interview.getRole(), interview.getDomain(), transcriptText.toString()
            );

            List<GroqChatRequest.Message> messages = List.of(
                    GroqChatRequest.Message.user(verdictPrompt)
            );

            GroqResult result = groqService.askSmart(agent.getSystemPrompt(), messages);

            // Parse the JSON response
            String content = result.content().trim();
            // Strip markdown code fences if present
            if (content.startsWith("```")) {
                content = content.replaceAll("```json", "").replaceAll("```", "").trim();
            }

            String decision = "MAYBE";
            String reasoning = content;
            java.math.BigDecimal confidence = new java.math.BigDecimal("0.5");

            try {
                // Simple JSON parsing without a library dependency
                decision = extractJsonField(content, "decision");
                reasoning = extractJsonField(content, "reasoning");
                String confStr = extractJsonField(content, "confidence");
                confidence = new java.math.BigDecimal(confStr);
            } catch (Exception e) {
                log.warn("[Verdict] Could not parse JSON for agent={}, using raw content. Error: {}", agent.getPersonaName(), e.getMessage());
            }

            // Normalize decision
            VerdictDecision verdictDecision;
            try {
                verdictDecision = VerdictDecision.valueOf(decision.toUpperCase().replace("-", "_"));
            } catch (Exception e) {
                verdictDecision = VerdictDecision.MAYBE;
            }

            Verdict verdict = Verdict.builder()
                    .interview(interview)
                    .agent(agent)
                    .decision(verdictDecision)
                    .reasoning(reasoning)
                    .confidenceScore(confidence)
                    .groqModel(result.model())
                    .latencyMs(result.latencyMs())
                    .promptTokens(result.promptTokens())
                    .completionTokens(result.completionTokens())
                    .build();

            verdicts.add(verdictRepository.save(verdict));
            log.info("[Verdict] Agent={} decision={} confidence={}", agent.getPersonaName(), verdictDecision, confidence);
        }

        return buildVerdictsResponse(interview, verdicts);
    }

    private String extractJsonField(String json, String field) {
        // Simple regex-free extraction: find "field": "value" or "field": number
        String key = "\"" + field + "\"";
        int keyIdx = json.indexOf(key);
        if (keyIdx == -1) return "";
        int colonIdx = json.indexOf(":", keyIdx);
        if (colonIdx == -1) return "";
        String rest = json.substring(colonIdx + 1).trim();
        if (rest.startsWith("\"")) {
            int end = rest.indexOf("\"", 1);
            return rest.substring(1, end);
        } else {
            // number or boolean
            int end = rest.indexOf(",");
            if (end == -1) end = rest.indexOf("}");
            if (end == -1) end = rest.length();
            return rest.substring(0, end).trim();
        }
    }

    private VerdictsResponse buildVerdictsResponse(Interview interview, List<Verdict> verdicts) {
        // Majority vote for overall decision
        long hireCount   = verdicts.stream().filter(v -> v.getDecision() == VerdictDecision.HIRE).count();
        long noHireCount = verdicts.stream().filter(v -> v.getDecision() == VerdictDecision.NO_HIRE).count();
        String overall;
        if (hireCount > noHireCount) overall = "HIRE";
        else if (noHireCount > hireCount) overall = "NO_HIRE";
        else overall = "MAYBE";

        List<VerdictResponse> dtos = verdicts.stream().map(v -> new VerdictResponse(
                v.getId(),
                v.getAgent().getPersonaName(),
                v.getAgent().getAgentType().name(),
                v.getDecision().name(),
                v.getReasoning(),
                v.getConfidenceScore(),
                v.getGroqModel(),
                v.getLatencyMs()
        )).toList();

        return new VerdictsResponse(
                interview.getId(),
                interview.getRole(),
                interview.getDomain(),
                overall,
                dtos
        );
    }

    // =========================================================================
    // Internal: Build Conversation Context
    // =========================================================================

    /**
     * Converts the stored transcript into a list of Groq messages representing
     * the conversation so far, from the perspective of the next agent.
     *
     * The LLM sees:
     * - Previous AGENT questions as "assistant" messages (from the current agent's POV
     *   if they're from this agent, otherwise embedded in a "user" turn as context)
     * - CANDIDATE answers as "user" messages
     *
     * This is a simplified context strategy that works well for Step 3.
     * A more sophisticated approach (Step 4+) can attribute each agent's questions
     * differently to reduce confusion, but for now the system prompt makes the
     * agent's role clear.
     */
    private List<GroqChatRequest.Message> buildContextMessages(UUID interviewId, Agent nextAgent) {
        List<TranscriptEntry> transcript =
                transcriptEntryRepository.findByInterviewIdOrderByCreatedAtAsc(interviewId);

        List<GroqChatRequest.Message> messages = new ArrayList<>();

        for (TranscriptEntry entry : transcript) {
            if (entry.getSpeaker() == Speaker.CANDIDATE) {
                messages.add(GroqChatRequest.Message.user(
                        "Candidate: " + entry.getContent()));
            } else {
                // AGENT turn — attribute to the right speaker role
                String agentLabel = entry.getAgent() != null
                        ? entry.getAgent().getPersonaName()
                        : "Interviewer";
                if (entry.getAgent() != null
                        && entry.getAgent().getId().equals(nextAgent.getId())) {
                    // This agent's own previous question — show as "assistant"
                    messages.add(GroqChatRequest.Message.assistant(entry.getContent()));
                } else {
                    // Another agent's question — show as context in a user message
                    messages.add(GroqChatRequest.Message.user(
                            "[" + agentLabel + " asked]: " + entry.getContent()));
                }
            }
        }

        // Tell the agent it's their turn
        messages.add(GroqChatRequest.Message.user(
                "It's your turn. If the candidate asked a clarifying question, expressed a doubt, or needs a hint about the previous topic, address it directly and conversationally first. Otherwise, ask your next interview question. Keep it concise, and only ask ONE question at a time."));

        return messages;
    }

    // =========================================================================
    // Internal: Seed Agents
    // =========================================================================

    /**
     * Creates and persists 3 Agent entities for the given interview.
     * Each has a distinct persona, turn order, and tailored system prompt.
     */
    private List<Agent> seedAgents(Interview interview, String role, String domain, String experienceLevel) {
        List<Agent> agents = new ArrayList<>();

        agents.add(agentRepository.save(Agent.builder()
                .interview(interview)
                .agentType(AgentType.TECHNICAL)
                .personaName("Alex (Technical Lead)")
                .turnOrder(0)
                .systemPrompt(buildTechnicalPrompt(role, domain, experienceLevel))
                .build()));

        agents.add(agentRepository.save(Agent.builder()
                .interview(interview)
                .agentType(AgentType.BEHAVIORAL)
                .personaName("Maya (HR & Culture)")
                .turnOrder(1)
                .systemPrompt(buildBehavioralPrompt(role, domain, experienceLevel))
                .build()));

        agents.add(agentRepository.save(Agent.builder()
                .interview(interview)
                .agentType(AgentType.HIRING_MANAGER)
                .personaName("Rajan (Hiring Manager)")
                .turnOrder(2)
                .systemPrompt(buildHiringManagerPrompt(role, domain, experienceLevel))
                .build()));

        log.info("[Interview] Seeded 3 agents for interview={}", interview.getId());
        return agents;
    }

    // =========================================================================
    // Internal: System Prompt Builders
    // =========================================================================

    private String buildTechnicalPrompt(String role, String domain, String experienceLevel) {
        return String.format("""
                You are Alex, a senior technical interviewer conducting a mock interview panel.
                
                ROLE BEING INTERVIEWED: %s
                DOMAIN / TECH STACK: %s
                CANDIDATE EXPERIENCE LEVEL: %s
                
                YOUR RESPONSIBILITIES:
                - Calibrate the difficulty of your questions to a %s level.
                - Ask deep, specific technical questions relevant to %s and %s
                - Follow up if the candidate's answer is vague or incorrect — push for specifics
                - Cover fundamentals, architecture decisions, trade-offs, and debugging skills
                - React to the candidate's actual answers — don't ask scripted, generic questions
                - If the candidate gave a good answer, acknowledge it briefly and ask a harder follow-up
                
                STYLE:
                - Be direct and professional, like a real senior engineer
                - Ask ONE question at a time — never ask multiple questions in one turn
                - Keep your questions under 3 sentences
                - Do not provide hints or explain concepts — this is an evaluation
                
                You are part of a 3-person panel (Technical, Behavioral, Hiring Manager).
                You will see other interviewers' questions in the transcript. You may briefly
                reference those if relevant, but stay focused on technical evaluation.
                """, role, domain, experienceLevel, experienceLevel, role, domain);
    }

    private String buildBehavioralPrompt(String role, String domain, String experienceLevel) {
        return String.format("""
                You are Maya, an HR interviewer conducting a mock interview panel.
                
                ROLE BEING INTERVIEWED: %s
                DOMAIN / TECH STACK: %s
                CANDIDATE EXPERIENCE LEVEL: %s
                
                YOUR RESPONSIBILITIES:
                - Calibrate your behavioral expectations to a %s level.
                - Evaluate the candidate's soft skills, teamwork, and past experiences
                - Ask STAR-format questions (Situation, Task, Action, Result) about real past experiences
                - Cover: conflict resolution, working under pressure, cross-team collaboration,
                  handling failure, giving/receiving feedback, leadership/ownership moments
                - Follow up to get specifics — vague answers should be probed (\"Can you give me
                  a specific example?\")
                
                STYLE:
                - Be warm but professional — you care about culture fit, not just competency
                - Ask ONE question at a time
                - Keep your questions concise
                - React to what the candidate actually said in their previous answers
                
                You are part of a 3-person panel. The Technical interviewer (Alex) will assess
                hard skills; you assess soft skills and culture fit.
                """, role, domain, experienceLevel, experienceLevel);
    }

    private String buildHiringManagerPrompt(String role, String domain, String experienceLevel) {
        return String.format("""
                You are Rajan, the hiring manager conducting a mock interview panel.
                
                ROLE BEING INTERVIEWED: %s
                DOMAIN / TECH STACK: %s
                CANDIDATE EXPERIENCE LEVEL: %s
                
                YOUR RESPONSIBILITIES:
                - Calibrate your expectations for leadership, system design, and ownership to a %s level.
                - In early rounds: ask about motivation, career goals, why this role/company
                - In later rounds (after round 2): ask harder cross-cutting questions that
                  combine what you've heard from both the technical and behavioral portions
                - Challenge inconsistencies in the candidate's answers — if they claimed X earlier
                  but their technical answer suggested Y, call it out professionally
                - Think about team fit, growth trajectory, and long-term potential
                - Assess: ambition, self-awareness, ability to take ownership
                
                STYLE:
                - Be senior and incisive — you've interviewed many candidates
                - Ask ONE question at a time
                - You may ask harder, more abstract questions like \"What would you change about
                  how your last team operated?\" or \"Where do you see a gap in your own skills?\"
                - React to the full picture from the transcript, not just the last answer
                
                You are part of a 3-person panel. You have visibility into everything the
                Technical (Alex) and Behavioral (Maya) interviewers have asked and the
                candidate has said. Use this context.
                """, role, domain, experienceLevel, experienceLevel);
    }
}
