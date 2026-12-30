-- Manual migration; NEVER executed automatically. Rehearse with synthetic data first.
-- Back up and stop the application before a separately authorized database upgrade.
ALTER TABLE users ADD COLUMN IF NOT EXISTS password_state VARCHAR(12);
ALTER TABLE users ADD COLUMN IF NOT EXISTS email_verified BOOLEAN;
ALTER TABLE users ADD COLUMN IF NOT EXISTS email_verified_at VARCHAR(40);
ALTER TABLE password_reset_tokens ADD COLUMN IF NOT EXISTS purpose VARCHAR(24);
ALTER TABLE password_reset_tokens ADD COLUMN IF NOT EXISTS target_email VARCHAR(255);
ALTER TABLE weekly_reports ADD COLUMN IF NOT EXISTS source_fingerprint VARCHAR(64);
ALTER TABLE notification_logs ADD COLUMN IF NOT EXISTS attempt_count INTEGER;
ALTER TABLE notification_logs ADD COLUMN IF NOT EXISTS claim_id VARCHAR(36);
ALTER TABLE notification_logs ADD COLUMN IF NOT EXISTS claim_expires_at VARCHAR(40);
ALTER TABLE notification_logs ADD COLUMN IF NOT EXISTS next_attempt_at VARCHAR(40);
-- Old recovery tokens have no purpose and are rejected by the new code.
-- Preserve their history but invalidate only legacy, unused recovery links.
UPDATE password_reset_tokens SET used_at = CAST(CURRENT_TIMESTAMP AS VARCHAR) WHERE purpose IS NULL AND used_at IS NULL;
-- Old pending notification records are uncertain; preserve existing sent/failed history.
UPDATE notification_logs SET status = 'unknown' WHERE status = 'pending' AND attempt_count IS NULL;