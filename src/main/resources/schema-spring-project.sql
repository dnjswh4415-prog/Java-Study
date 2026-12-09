CREATE TABLE IF NOT EXISTS spring_project_attempts(
 id VARCHAR(36) PRIMARY KEY, challenge_id VARCHAR(80) NOT NULL, revision VARCHAR(80) NOT NULL,
 source_json CLOB NOT NULL, result VARCHAR(20) NOT NULL, passed INT NOT NULL,total INT NOT NULL,
 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
 CHECK(passed>=0 AND passed<=total AND total>0)
);
CREATE INDEX IF NOT EXISTS idx_spring_project_attempts ON spring_project_attempts(challenge_id,created_at);

ALTER TABLE spring_project_attempts ADD COLUMN IF NOT EXISTS engine VARCHAR(10) DEFAULT 'H2' NOT NULL;
ALTER TABLE spring_project_attempts ADD COLUMN IF NOT EXISTS case_json CLOB;

ALTER TABLE spring_project_attempts ADD COLUMN IF NOT EXISTS training_context VARCHAR(20) DEFAULT 'STANDALONE' NOT NULL;
