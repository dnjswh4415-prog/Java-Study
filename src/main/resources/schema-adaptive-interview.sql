CREATE TABLE IF NOT EXISTS adaptive_interviews(
 id VARCHAR(36) PRIMARY KEY, case_id VARCHAR(80) NOT NULL, node_id VARCHAR(80) NOT NULL, title VARCHAR(160) NOT NULL, domain VARCHAR(20) NOT NULL,
 snapshot CLOB NOT NULL, status VARCHAR(20) NOT NULL, answer CLOB, confidence VARCHAR(20), followup CLOB, followup_reference CLOB, followup_answer CLOB,
 accuracy INT, reasoning INT, application_score INT, verification INT, review_rating VARCHAR(20),
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, assessed_at TIMESTAMP
);
CREATE TABLE IF NOT EXISTS adaptive_interview_reviews(
 case_id VARCHAR(80) PRIMARY KEY, node_id VARCHAR(80) NOT NULL, title VARCHAR(160) NOT NULL,
 due_date DATE NOT NULL, attempts INT NOT NULL, last_review DATE NOT NULL, rating VARCHAR(20) NOT NULL
);
CREATE TABLE IF NOT EXISTS adaptive_interview_lock(id INT PRIMARY KEY);
MERGE INTO adaptive_interview_lock(id) KEY(id) VALUES(1);
CREATE TABLE IF NOT EXISTS adaptive_interview_ai(
 session_id VARCHAR(36) PRIMARY KEY REFERENCES adaptive_interviews(id), status VARCHAR(20) NOT NULL,
 model VARCHAR(80), feedback_json CLOB, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS adaptive_followup_attempts(
 session_id VARCHAR(36) PRIMARY KEY REFERENCES adaptive_interviews(id), status VARCHAR(20) NOT NULL,
 model VARCHAR(80), created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL
);
ALTER TABLE adaptive_interviews ADD COLUMN IF NOT EXISTS followup_origin VARCHAR(20) DEFAULT 'PREPARED' NOT NULL;
