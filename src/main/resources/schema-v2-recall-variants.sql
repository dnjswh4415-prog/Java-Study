-- Keep the original concept group IDs and their review schedules stable.
CREATE TABLE IF NOT EXISTS recall_question_variants (
    question_id BIGINT NOT NULL REFERENCES recall_questions(id),
    variant_key VARCHAR(32) NOT NULL CHECK (variant_key <> 'BASE'),
    title VARCHAR(120) NOT NULL,
    prompt VARCHAR(1600) NOT NULL,
    reference_answer VARCHAR(2400) NOT NULL,
    rubric VARCHAR(1800) NOT NULL,
    version_label VARCHAR(80) NOT NULL,
    difficulty VARCHAR(16) NOT NULL CHECK (difficulty IN ('FOUNDATION', 'APPLICATION')),
    PRIMARY KEY (question_id, variant_key)
);
-- Null is deliberately retained for metadata not captured by the previous release.
ALTER TABLE recall_sessions ADD COLUMN IF NOT EXISTS variant_key_snapshot VARCHAR(32);
ALTER TABLE recall_sessions ADD COLUMN IF NOT EXISTS difficulty_snapshot VARCHAR(16);
ALTER TABLE recall_sessions ADD COLUMN IF NOT EXISTS previous_exposures_snapshot BIGINT;
