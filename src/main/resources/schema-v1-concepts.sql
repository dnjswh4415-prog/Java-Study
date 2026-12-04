-- Additive concept tagging; no existing diagnostic or practice row is rewritten.
CREATE TABLE IF NOT EXISTS diagnostic_concept_tags (
    question_id BIGINT PRIMARY KEY REFERENCES questions(id),
    concept_key VARCHAR(48) NOT NULL,
    concept_title VARCHAR(120) NOT NULL
);

-- Frozen at session creation (or first upgrade for legacy items) so later tag edits do not rename history.
CREATE TABLE IF NOT EXISTS diagnostic_item_concepts (
    session_id BIGINT NOT NULL,
    question_id BIGINT NOT NULL,
    concept_key VARCHAR(48) NOT NULL,
    concept_title VARCHAR(120) NOT NULL,
    PRIMARY KEY (session_id, question_id),
    FOREIGN KEY (session_id, question_id) REFERENCES diagnostic_items(session_id, question_id)
);
CREATE INDEX IF NOT EXISTS idx_diagnostic_item_concepts_key ON diagnostic_item_concepts(concept_key);
