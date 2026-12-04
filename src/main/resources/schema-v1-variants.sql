-- NULL means unknown for legacy sessions: never fabricate a historical exposure count.
ALTER TABLE diagnostic_items ADD COLUMN IF NOT EXISTS prior_exposure_count BIGINT
    CHECK (prior_exposure_count >= 0);
