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
