-- Additional schema applied after the legacy schema; idempotent for an existing local H2 DB.
CREATE TABLE IF NOT EXISTS question_meta (
    question_id BIGINT PRIMARY KEY REFERENCES questions(id),
    track VARCHAR(12) NOT NULL CHECK (track IN ('PRACTICE', 'DIAGNOSTIC')),
    difficulty VARCHAR(12) NOT NULL CHECK (difficulty IN ('BASIC', 'INTERMEDIATE')),
    prerequisite_concept_id BIGINT REFERENCES concept_cards(id),
    source_url VARCHAR(300),
    version_label VARCHAR(80) NOT NULL
);

CREATE TABLE IF NOT EXISTS concept_links (
    from_concept_id BIGINT NOT NULL REFERENCES concept_cards(id),
    to_concept_id BIGINT NOT NULL REFERENCES concept_cards(id),
    PRIMARY KEY(from_concept_id, to_concept_id),
    CHECK (from_concept_id <> to_concept_id)
);

-- Explicit diagnostic-to-practice pointers; never infer a relevant exercise from topic id alone.
CREATE TABLE IF NOT EXISTS diagnostic_practice_links (
    diagnostic_question_id BIGINT PRIMARY KEY REFERENCES questions(id),
    practice_question_id BIGINT NOT NULL REFERENCES questions(id)
);

-- Opt-in local-only guidance for a completed diagnostic; survives restart.
CREATE TABLE IF NOT EXISTS diagnostic_ai_guides (
    session_id BIGINT PRIMARY KEY REFERENCES diagnostic_sessions(id),
    model VARCHAR(80) NOT NULL,
    guidance VARCHAR(4000) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
