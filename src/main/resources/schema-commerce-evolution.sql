CREATE TABLE IF NOT EXISTS commerce_evolution_attempts(
 id VARCHAR(36) PRIMARY KEY, stage INT NOT NULL CHECK(stage BETWEEN 1 AND 3),
 revision VARCHAR(64) NOT NULL, engine VARCHAR(10) NOT NULL,
 result VARCHAR(10) NOT NULL, passed INT NOT NULL, total INT NOT NULL,
 source_hash VARCHAR(64) NOT NULL, baseline_id VARCHAR(36) REFERENCES commerce_evolution_attempts(id),
 source_json CLOB NOT NULL, case_json CLOB NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_evolution_attempt_stage ON commerce_evolution_attempts(stage,revision,engine,source_hash);
