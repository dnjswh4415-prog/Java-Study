CREATE TABLE IF NOT EXISTS retention_sessions (
 id VARCHAR(36) PRIMARY KEY, created_at TIMESTAMP NOT NULL, status VARCHAR(20) NOT NULL
);
CREATE TABLE IF NOT EXISTS retention_items (
 session_id VARCHAR(36) NOT NULL REFERENCES retention_sessions(id), position INT NOT NULL,
 card_id VARCHAR(100) NOT NULL, revision VARCHAR(80) NOT NULL, answer CLOB,
 rating VARCHAR(20), assessed_at TIMESTAMP, PRIMARY KEY(session_id,position)
);
CREATE TABLE IF NOT EXISTS retention_schedule (
 card_id VARCHAR(100) PRIMARY KEY, revision VARCHAR(80) NOT NULL, stage INT NOT NULL,
 due_date DATE NOT NULL, last_review DATE NOT NULL, attempts INT NOT NULL, lapses INT NOT NULL
);

CREATE TABLE IF NOT EXISTS retention_write_lock(id INT PRIMARY KEY);
MERGE INTO retention_write_lock(id) KEY(id) VALUES(1);

ALTER TABLE retention_items ADD COLUMN IF NOT EXISTS rating_origin VARCHAR(20) DEFAULT 'SELF' NOT NULL;
CREATE TABLE IF NOT EXISTS retention_ai_assessments (
 session_id VARCHAR(36) NOT NULL, position INT NOT NULL, model VARCHAR(80) NOT NULL, verdict VARCHAR(20) NOT NULL,
 assessment_json CLOB NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 PRIMARY KEY(session_id,position), FOREIGN KEY(session_id,position) REFERENCES retention_items(session_id,position)
);
CREATE TABLE IF NOT EXISTS personal_prerequisites (
 target_id VARCHAR(80) NOT NULL, prerequisite_id VARCHAR(80) NOT NULL, reason VARCHAR(500) NOT NULL,
 PRIMARY KEY(target_id,prerequisite_id)
);
