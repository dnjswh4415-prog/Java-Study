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
