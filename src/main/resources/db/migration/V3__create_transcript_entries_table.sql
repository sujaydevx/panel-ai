-- =============================================================================
-- V3: transcript_entries table
--
-- Stores every utterance in the interview in chronological order.
-- Both AGENT questions and CANDIDATE answers are rows here.
-- Groq latency/token metadata is stored here for per-turn observability
-- without duplicating data across tables.
-- =============================================================================

CREATE TABLE IF NOT EXISTS transcript_entries (
    id                UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    interview_id      UUID        NOT NULL REFERENCES interviews(id) ON DELETE CASCADE,
    agent_id          UUID        REFERENCES agents(id),   -- NULL when speaker = CANDIDATE
    round_number      INT         NOT NULL,                 -- which round this entry belongs to
    speaker           VARCHAR(20) NOT NULL,                 -- AGENT | CANDIDATE
    content           TEXT        NOT NULL,                 -- the actual text spoken/typed
    -- Groq call metadata (NULL for CANDIDATE entries — no LLM involved)
    groq_model        VARCHAR(100),
    latency_ms        BIGINT,
    prompt_tokens     INT,
    completion_tokens INT,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT chk_transcript_speaker
        CHECK (speaker IN ('AGENT', 'CANDIDATE')),
    CONSTRAINT chk_transcript_round
        CHECK (round_number >= 0),
    -- agent_id must be set when speaker = AGENT
    CONSTRAINT chk_transcript_agent_consistency
        CHECK (
            (speaker = 'AGENT'     AND agent_id IS NOT NULL) OR
            (speaker = 'CANDIDATE' AND agent_id IS NULL)
        )
);

CREATE INDEX IF NOT EXISTS idx_transcript_interview_id
    ON transcript_entries (interview_id);

CREATE INDEX IF NOT EXISTS idx_transcript_round
    ON transcript_entries (interview_id, round_number);

CREATE INDEX IF NOT EXISTS idx_transcript_created_at
    ON transcript_entries (interview_id, created_at);

COMMENT ON TABLE  transcript_entries                   IS 'Ordered log of all utterances in an interview session';
COMMENT ON COLUMN transcript_entries.speaker           IS 'AGENT (LLM-generated) or CANDIDATE (human input)';
COMMENT ON COLUMN transcript_entries.content           IS 'Raw text of the question asked or answer given';
COMMENT ON COLUMN transcript_entries.groq_model        IS 'Groq model used for this LLM call (NULL for candidate entries)';
COMMENT ON COLUMN transcript_entries.latency_ms        IS 'Wall-clock milliseconds for the Groq call (NULL for candidate entries)';
COMMENT ON COLUMN transcript_entries.prompt_tokens     IS 'Input token count reported by Groq';
COMMENT ON COLUMN transcript_entries.completion_tokens IS 'Output token count reported by Groq';
