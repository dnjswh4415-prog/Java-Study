CREATE TABLE IF NOT EXISTS daily_learning_plans(
 plan_day DATE PRIMARY KEY, minutes INT NOT NULL, target_id VARCHAR(80) NOT NULL, snapshot CLOB NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS daily_learning_marks(
 plan_day DATE NOT NULL REFERENCES daily_learning_plans(plan_day), step_id VARCHAR(40) NOT NULL, marked_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY(plan_day,step_id)
);
CREATE TABLE IF NOT EXISTS daily_learning_lock(id INT PRIMARY KEY);
MERGE INTO daily_learning_lock(id) KEY(id) VALUES(1);
