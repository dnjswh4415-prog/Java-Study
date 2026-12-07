CREATE TABLE IF NOT EXISTS blank_exam_attempts (
 id VARCHAR(36) PRIMARY KEY, task_id VARCHAR(40) NOT NULL, revision VARCHAR(40) NOT NULL,
 source_code CLOB NOT NULL, passed INT NOT NULL, total INT NOT NULL, feedback VARCHAR(300) NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Voluntary self-report; legacy submissions stay unknown.
ALTER TABLE blank_exam_attempts ADD COLUMN IF NOT EXISTS assistance VARCHAR(24) DEFAULT 'UNKNOWN' NOT NULL;
ALTER TABLE blank_exam_attempts ADD COLUMN IF NOT EXISTS reported_minutes INT;
