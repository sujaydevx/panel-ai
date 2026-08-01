-- =============================================================================
-- V4: verdicts table
--
-- Stores each agent's final hire/no-hire decision after all rounds are done.
-- Each (interview_id, agent_id) pair is unique — one verdict per agent.
-- confidence_score is optional but useful for the stats dashboard.
-- =============================================================================

CREATE TABLE IF NOT EXISTS verdicts (
    id               UUID           PRIMARY KEY DEFAULT gen_random_uuid(),
    interview_id     UUID           NOT NULL REFERENCES interviews(id) ON DELETE CASCADE,
    agent_id         UUID           NOT NULL REFERENCES agents(id)    ON DELETE CASCADE,
    decision         VARCHAR(20)    NOT NULL,            -- HIRE | NO_HIRE | MAYBE
    reasoning        TEXT           NOT NULL,            -- agent's full written reasoning
    confidence_score NUMERIC(3, 2),                      -- 0.00–1.00, optional
    -- Groq call metadata
    groq_model       VARCHAR(100),
    latency_ms       BIGINT,
    prompt_tokens    INT,
    completion_tokens INT,
    created_at       TIMESTAMPTZ    NOT NULL DEFAULT now(),

    CONSTRAINT chk_verdicts_decision
        CHECK (decision IN ('HIRE', 'NO_HIRE', 'MAYBE')),
    CONSTRAINT chk_verdicts_confidence
        CHECK (confidence_score IS NULL OR (confidence_score >= 0.00 AND confidence_score <= 1.00)),
    CONSTRAINT uq_verdicts_interview_agent
        UNIQUE (interview_id, agent_id)
);

CREATE INDEX IF NOT EXISTS idx_verdicts_interview_id
    ON verdicts (interview_id);

COMMENT ON TABLE  verdicts                   IS 'Final hire/no-hire decision from each agent after all rounds';
COMMENT ON COLUMN verdicts.decision          IS 'HIRE | NO_HIRE | MAYBE';
COMMENT ON COLUMN verdicts.reasoning         IS 'Agent''s full written explanation of the verdict';
COMMENT ON COLUMN verdicts.confidence_score  IS 'Optional 0.00–1.00 confidence; parsed from LLM JSON output';
COMMENT ON COLUMN verdicts.groq_model        IS 'Model used to generate this verdict (likely the smart model)';
COMMENT ON COLUMN verdicts.latency_ms        IS 'Wall-clock ms for the verdict Groq call';
