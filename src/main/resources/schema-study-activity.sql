CREATE TABLE IF NOT EXISTS study_activity_lock(id INT PRIMARY KEY);
MERGE INTO study_activity_lock(id) KEY(id) VALUES(1);
CREATE TABLE IF NOT EXISTS study_activity_sessions(
 id VARCHAR(36) PRIMARY KEY,node_id VARCHAR(80) NOT NULL,
 last_at_ms BIGINT NOT NULL,last_kind VARCHAR(20) NOT NULL,active BOOLEAN NOT NULL
);
CREATE TABLE IF NOT EXISTS study_activity_daily(
 study_day DATE NOT NULL,node_id VARCHAR(80) NOT NULL,kind VARCHAR(20) NOT NULL,
 observed_ms BIGINT NOT NULL CHECK(observed_ms>=0),
 PRIMARY KEY(study_day,node_id,kind)
);
