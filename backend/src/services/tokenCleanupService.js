const { execute } = require('../config/db');

const CLEANUP_INTERVAL_MS = 6 * 60 * 60 * 1000;
const LEGACY_TOKEN_RETENTION_MS = 7 * 24 * 60 * 60 * 1000;

let cleanupTimer = null;

/**
 * Removes revoked tokens whose expiry has passed (or legacy rows older than a week).
 * Rows are only needed until the underlying JWT expires.
 */
function cleanupRevokedTokens(now = new Date()) {
  const nowIso = now.toISOString();
  const legacyCutoff = new Date(now.getTime() - LEGACY_TOKEN_RETENTION_MS).toISOString();

  const expired = execute(
    'DELETE FROM revoked_tokens WHERE expires_at IS NOT NULL AND expires_at < ?',
    [nowIso]
  );
  const legacy = execute(
    'DELETE FROM revoked_tokens WHERE expires_at IS NULL AND revoked_at < ?',
    [legacyCutoff]
  );

  return { expired, legacy };
}

function startRevokedTokenCleanup() {
  if (cleanupTimer) return cleanupTimer;

  cleanupTimer = setInterval(() => {
    try {
      const removed = cleanupRevokedTokens();
      if (removed.expired + removed.legacy > 0) {
        console.log('[tokenCleanup] removed', removed.expired + removed.legacy, 'revoked tokens');
      }
    } catch (error) {
      console.error('[tokenCleanup] failed:', error.message);
    }
  }, CLEANUP_INTERVAL_MS);

  cleanupTimer.unref?.();
  return cleanupTimer;
}

module.exports = {
  cleanupRevokedTokens,
  startRevokedTokenCleanup
};
