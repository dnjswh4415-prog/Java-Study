-- Additive local single-user history. Existing daily plans and assessment records are untouched.
CREATE TABLE IF NOT EXISTS curriculum_history_lock(id INT PRIMARY KEY);
MERGE INTO curriculum_history_lock(id) KEY(id) VALUES(1);
CREATE TABLE IF NOT EXISTS curriculum_plan_history(
 id VARCHAR(36) PRIMARY KEY,
 goal_id VARCHAR(36) NOT NULL,
 version INT NOT NULL CHECK(version>0),
 target_id VARCHAR(80) NOT NULL,
 skip_observed BOOLEAN NOT NULL,
 snapshot CLOB NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE(goal_id,version)
);
CREATE TABLE IF NOT EXISTS curriculum_day_marks(
 plan_id VARCHAR(36) NOT NULL REFERENCES curriculum_plan_history(id),
 study_day DATE NOT NULL,
 marked_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 PRIMARY KEY(plan_id,study_day)
);
