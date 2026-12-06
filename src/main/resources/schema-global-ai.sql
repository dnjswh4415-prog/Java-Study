CREATE TABLE IF NOT EXISTS global_ai_lock(id INT PRIMARY KEY);
MERGE INTO global_ai_lock(id) KEY(id) VALUES(1);
CREATE TABLE IF NOT EXISTS global_ai_calls(
 id VARCHAR(36) PRIMARY KEY, provider VARCHAR(20) NOT NULL, pool VARCHAR(20) NOT NULL,
 call_day DATE NOT NULL, outcome VARCHAR(20) NOT NULL, input_tokens INT, output_tokens INT,
 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_global_ai_day ON global_ai_calls(call_day,pool);
