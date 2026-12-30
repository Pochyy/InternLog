-- Representative pre-P0/P1 H2 schema derived from the original JPA entities.
-- All records are synthetic and every table is represented.
CREATE TABLE users (
 user_id VARCHAR(36) PRIMARY KEY, google_id VARCHAR(255) UNIQUE, email VARCHAR(255) NOT NULL UNIQUE,
 full_name VARCHAR(100) NOT NULL, password_hash VARCHAR(100) NOT NULL, role VARCHAR(20) NOT NULL,
 profile_picture_url VARCHAR(500), student_id_number VARCHAR(30), contact_number VARCHAR(20),
 academic_program VARCHAR(120), created_at VARCHAR(40) NOT NULL, updated_at VARCHAR(40),
 last_login_at VARCHAR(40), token_version INT NOT NULL
);
CREATE TABLE ojt_profiles (
 profile_id VARCHAR(36) PRIMARY KEY, user_id VARCHAR(36) NOT NULL UNIQUE REFERENCES users(user_id),
 company_name VARCHAR(200) NOT NULL, required_hours DOUBLE PRECISION NOT NULL, rendered_hours DOUBLE PRECISION NOT NULL,
 start_date VARCHAR(10) NOT NULL, working_days VARCHAR(200) NOT NULL, estimated_completion_date VARCHAR(10), updated_at VARCHAR(40) NOT NULL
);
CREATE TABLE daily_time_logs (
 log_id VARCHAR(36) PRIMARY KEY, user_id VARCHAR(36) NOT NULL REFERENCES users(user_id),
 log_date VARCHAR(10) NOT NULL, time_in VARCHAR(5) NOT NULL, time_out VARCHAR(5), break_minutes INT NOT NULL,
 rendered_minutes INT NOT NULL, status VARCHAR(20) NOT NULL, created_at VARCHAR(40) NOT NULL, updated_at VARCHAR(40) NOT NULL,
 UNIQUE(user_id,log_date)
);
CREATE TABLE journal_entries (
 journal_id VARCHAR(36) PRIMARY KEY, user_id VARCHAR(36) NOT NULL REFERENCES users(user_id),
 entry_date VARCHAR(10) NOT NULL, raw_notes VARCHAR(10000) NOT NULL, polished_content VARCHAR(15000),
 skills_learned VARCHAR(3000), challenges_encountered VARCHAR(3000), ai_assisted BOOLEAN NOT NULL,
 created_at VARCHAR(40) NOT NULL, updated_at VARCHAR(40) NOT NULL, UNIQUE(user_id,entry_date)
);
CREATE TABLE weekly_reports (
 report_id VARCHAR(36) PRIMARY KEY, user_id VARCHAR(36) NOT NULL REFERENCES users(user_id),
 week_start VARCHAR(10) NOT NULL, week_end VARCHAR(10) NOT NULL, total_minutes INT NOT NULL, summary VARCHAR(5000) NOT NULL,
 created_at VARCHAR(40) NOT NULL, updated_at VARCHAR(40) NOT NULL, UNIQUE(user_id,week_start)
);
CREATE TABLE password_reset_tokens (
 reset_id VARCHAR(36) PRIMARY KEY, user_id VARCHAR(36) NOT NULL REFERENCES users(user_id), token_hash VARCHAR(64) NOT NULL UNIQUE,
 expires_at VARCHAR(40) NOT NULL, used_at VARCHAR(40), created_at VARCHAR(40) NOT NULL
);
CREATE TABLE notification_logs (
 notification_id VARCHAR(36) PRIMARY KEY, user_id VARCHAR(36) NOT NULL REFERENCES users(user_id),
 notification_type VARCHAR(50) NOT NULL, reference_date VARCHAR(10) NOT NULL, sent_at VARCHAR(40), status VARCHAR(20) NOT NULL,
 provider_message_id VARCHAR(255), error_message VARCHAR(500), UNIQUE(user_id,notification_type,reference_date)
);
CREATE TABLE revoked_tokens (token VARCHAR(512) PRIMARY KEY, revoked_at VARCHAR(40) NOT NULL, expires_at VARCHAR(40));
CREATE TABLE scheduler_locks (lock_key VARCHAR(100) PRIMARY KEY, owner_id VARCHAR(36) NOT NULL, acquired_at VARCHAR(40) NOT NULL, expires_at VARCHAR(40) NOT NULL);
INSERT INTO users(user_id,email,google_id,password_hash,full_name,role,created_at,token_version) VALUES
 ('legacy','legacy@example.invalid','stored-sub','synthetic-hash','Legacy Student','student','2025-04-01T00:00:00Z',2),
 ('password-only','password@example.invalid',NULL,'password-fixture','Password Student','student','2025-04-01T00:00:00Z',0),
 ('other-google','google@example.invalid','another-sub','unknown-fixture','Another Student','student','2025-04-01T00:00:00Z',1);
INSERT INTO ojt_profiles VALUES('profile','legacy','Synthetic Lab',300,8,'2025-04-01','Monday,Tuesday,Wednesday,Thursday,Friday',NULL,'2025-04-01T00:00:00Z');
INSERT INTO daily_time_logs VALUES('log','legacy','2025-04-01','08:00','17:00',60,480,'completed','2025-04-01T00:00:00Z','2025-04-01T00:00:00Z');
INSERT INTO journal_entries VALUES('journal','legacy','2025-04-01','original notes','polished notes','skills','challenges',TRUE,'2025-04-01T00:00:00Z','2025-04-01T00:00:00Z');
INSERT INTO weekly_reports VALUES('report','legacy','2025-03-31','2025-04-06',480,'original summary','2025-04-01T00:00:00Z','2025-04-01T00:00:00Z');
INSERT INTO password_reset_tokens VALUES('old-reset','legacy','synthetic-token-hash','2025-04-01T00:15:00Z',NULL,'2025-04-01T00:00:00Z');
INSERT INTO notification_logs(notification_id,user_id,notification_type,reference_date,status) VALUES
 ('sent','legacy','journal','2025-04-01','sent'),('pending','legacy','journal','2025-04-02','pending'),('failed','legacy','journal','2025-04-03','failed');
INSERT INTO revoked_tokens VALUES('synthetic-revoked','2025-04-01T00:00:00Z','2025-04-02T00:00:00Z');
INSERT INTO scheduler_locks VALUES('synthetic-lock','synthetic-owner','2025-04-01T00:00:00Z','2025-04-01T00:10:00Z');
