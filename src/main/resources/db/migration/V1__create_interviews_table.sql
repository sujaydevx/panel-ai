-- =============================================================================
-- V1: interviews table
--
-- Stores one row per interview session. Tracks the role/domain the candidate
-- is being interviewed for, the current progress (round count), and overall
-- status. Flyway uses the V-prefix versioning; do not rename this file.
-- =============================================================================

CREATE TABLE IF NOT EXISTS interviews (
    id               UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    role             VARCHAR(100) NOT NULL,           -- e.g. "Backend Developer"
    domain           VARCHAR(100) NOT NULL,           -- e.g. "Java/Spring"
    status           VARCHAR(20)  NOT NULL DEFAULT 'IN_PROGRESS',
                                                      -- IN_PROGRESS | COMPLETED | ABANDONED
    rounds_per_agent INT          NOT NULL DEFAULT 4, -- how many rounds each agent gets
    current_round    INT          NOT NULL DEFAULT 0, -- 0-indexed round counter
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT chk_interviews_status
        CHECK (status IN ('IN_PROGRESS', 'COMPLETED', 'ABANDONED')),
    CONSTRAINT chk_interviews_rounds
        CHECK (rounds_per_agent BETWEEN 1 AND 20),
    CONSTRAINT chk_interviews_current_round
        CHECK (current_round >= 0)
);

COMMENT ON TABLE  interviews                  IS 'One row per mock interview session';
COMMENT ON COLUMN interviews.role             IS 'The job role being interviewed for (e.g. Backend Developer)';
COMMENT ON COLUMN interviews.domain           IS 'Specific domain/stack (e.g. Java/Spring, React, ML)';
COMMENT ON COLUMN interviews.status           IS 'IN_PROGRESS while ongoing, COMPLETED after verdicts generated';
COMMENT ON COLUMN interviews.rounds_per_agent IS 'How many question rounds each agent gets before verdict';
COMMENT ON COLUMN interviews.current_round    IS 'Current global round index (incremented after all 3 agents speak)';
