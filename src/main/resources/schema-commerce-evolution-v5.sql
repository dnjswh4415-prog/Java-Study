CREATE TABLE IF NOT EXISTS commerce_evolution_v5_attempts(
 id VARCHAR(36) PRIMARY KEY, stage INT NOT NULL CHECK(stage=5),
 revision VARCHAR(64) NOT NULL, engine VARCHAR(10) NOT NULL,
 result VARCHAR(10) NOT NULL, passed INT NOT NULL, total INT NOT NULL,
 source_hash VARCHAR(64) NOT NULL, baseline_id VARCHAR(36) NOT NULL REFERENCES commerce_evolution_v4_attempts(id),
 source_json CLOB NOT NULL, case_json CLOB NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_evolution_v5_attempt ON commerce_evolution_v5_attempts(revision,engine,source_hash);
CREATE VIEW IF NOT EXISTS commerce_evolution_v5_all_attempts AS
 SELECT id,stage,revision,engine,result,passed,total,source_hash,baseline_id,source_json,case_json,created_at FROM commerce_evolution_all_attempts
 UNION ALL
 SELECT id,stage,revision,engine,result,passed,total,source_hash,baseline_id,source_json,case_json,created_at FROM commerce_evolution_v5_attempts;
