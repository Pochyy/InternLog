const crypto = require('crypto');
const fs = require('fs');
const path = require('path');
const { DB_PATH } = require('../config/db');

const PROCESS_OWNER_ID = crypto.randomUUID();
const DEFAULT_TTL_MINUTES = 120;
const LOCK_DIR = path.join(path.dirname(DB_PATH), '.internlog-scheduler-locks');

function lockPath(lockKey) {
  const safeKey = String(lockKey).replace(/[^A-Za-z0-9._-]/g, '_');
  return path.join(LOCK_DIR, `${safeKey}.lock`);
}

function readLock(file) {
  try {
    return JSON.parse(fs.readFileSync(file, 'utf8'));
  } catch (error) {
    return null;
  }
}

/**
 * Cross-process scheduler lock backed by an atomic exclusive file create.
 * The lock is kept for the whole window (not released on success) so a second
 * instance does not run the same reminder batch later that day.
 */
function acquireSchedulerLock(lockKey, ttlMinutes = Number(process.env.SCHEDULER_LOCK_TTL_MINUTES || DEFAULT_TTL_MINUTES)) {
  fs.mkdirSync(LOCK_DIR, { recursive: true });
  const file = lockPath(lockKey);
  const now = Date.now();

  const existing = readLock(file);
  if (existing && Number(existing.expiresAt) > now) {
    return false;
  }

  if (existing) {
    try {
      fs.unlinkSync(file);
    } catch (error) {
      if (error.code !== 'ENOENT') return false;
    }
  }

  try {
    const descriptor = fs.openSync(file, 'wx');
    fs.writeSync(
      descriptor,
      JSON.stringify({
        ownerId: PROCESS_OWNER_ID,
        acquiredAt: new Date(now).toISOString(),
        expiresAt: now + Math.max(1, Number(ttlMinutes) || DEFAULT_TTL_MINUTES) * 60 * 1000
      })
    );
    fs.closeSync(descriptor);
    return true;
  } catch (error) {
    if (error.code === 'EEXIST') return false;
    throw error;
  }
}

function releaseSchedulerLock(lockKey) {
  const file = lockPath(lockKey);
  const existing = readLock(file);
  if (!existing) return false;

  if (existing.ownerId !== PROCESS_OWNER_ID) return false;

  try {
    fs.unlinkSync(file);
    return true;
  } catch (error) {
    return false;
  }
}

function cleanupExpiredSchedulerLocks(now = Date.now()) {
  if (!fs.existsSync(LOCK_DIR)) return 0;

  let removed = 0;
  for (const entry of fs.readdirSync(LOCK_DIR)) {
    if (!entry.endsWith('.lock')) continue;
    const file = path.join(LOCK_DIR, entry);
    const existing = readLock(file);
    if (!existing || Number(existing.expiresAt) <= now) {
      try {
        fs.unlinkSync(file);
        removed += 1;
      } catch (error) {
        // Another process may have cleaned it first.
      }
    }
  }
  return removed;
}

module.exports = {
  acquireSchedulerLock,
  releaseSchedulerLock,
  cleanupExpiredSchedulerLocks
};
