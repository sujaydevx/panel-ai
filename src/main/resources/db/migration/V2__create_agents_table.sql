-- =============================================================================
-- V2: agents table
--
-- Stores the 3 AI interviewer agents seeded at interview start.
-- Each agent has a distinct persona, system prompt, and turn_order that
-- determines round-robin sequencing: 0=Technical, 1=Behavioral, 2=HiringManager.
-- =============================================================================

CREATE TABLE IF NOT EXISTS agents (
    id            UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    interview_id  UUID         NOT NULL REFERENCES interviews(id) ON DELETE CASCADE,
    agent_type    VARCHAR(30)  NOT NULL,     -- TECHNICAL | BEHAVIORAL | HIRING_MANAGER
    persona_name  VARCHAR(100) NOT NULL,     -- display name shown in UI
    system_prompt TEXT         NOT NULL,     -- full system prompt injected for this agent
    turn_order    INT          NOT NULL,     -- 0, 1, or 2 — determines who speaks next
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT chk_agents_type
        CHECK (agent_type IN ('TECHNICAL', 'BEHAVIORAL', 'HIRING_MANAGER')),
    CONSTRAINT chk_agents_turn_order
        CHECK (turn_order IN (0, 1, 2)),
    CONSTRAINT uq_agents_interview_type
        UNIQUE (interview_id, agent_type),
    CONSTRAINT uq_agents_interview_turn
        UNIQUE (interview_id, turn_order)
);

CREATE INDEX IF NOT EXISTS idx_agents_interview_id
    ON agents (interview_id);

COMMENT ON TABLE  agents               IS 'AI interviewer personas seeded per interview session';
COMMENT ON COLUMN agents.agent_type    IS 'TECHNICAL | BEHAVIORAL | HIRING_MANAGER';
COMMENT ON COLUMN agents.persona_name  IS 'Human-readable persona name shown in the interview UI';
COMMENT ON COLUMN agents.system_prompt IS 'Full LLM system prompt including role, domain, and persona instructions';
COMMENT ON COLUMN agents.turn_order    IS '0=Technical (first), 1=Behavioral, 2=HiringManager';
