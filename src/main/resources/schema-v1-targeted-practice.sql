-- Editorial topic labels for practice links, not a mastery/assessment model.
CREATE TABLE IF NOT EXISTS practice_concept_tags (
    question_id BIGINT PRIMARY KEY REFERENCES questions(id),
    concept_key VARCHAR(48) NOT NULL
);

-- Freeze the link used by a diagnostic so future content edits do not rewrite its result.
-- UPGRADE_CURRENT is the link observed during upgrade, not reconstructed historical evidence.
CREATE TABLE IF NOT EXISTS diagnostic_item_practice_links (
    session_id BIGINT NOT NULL,
    question_id BIGINT NOT NULL,
    practice_question_id BIGINT NOT NULL REFERENCES questions(id),
    snapshot_basis VARCHAR(20) NOT NULL CHECK (snapshot_basis IN ('SESSION_START', 'UPGRADE_CURRENT')),
    PRIMARY KEY (session_id, question_id),
    FOREIGN KEY (session_id, question_id) REFERENCES diagnostic_items(session_id, question_id)
);
