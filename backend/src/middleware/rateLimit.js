const stores = new Map();
const MAX_TRACKED_KEYS = 5000;

function clientKey(req) {
  return req.ip || req.socket?.remoteAddress || 'unknown';
}

function pruneExpired(now) {
  if (stores.size <= MAX_TRACKED_KEYS) return;
  for (const [key, entry] of stores.entries()) {
    if (entry.resetAt <= now) stores.delete(key);
  }
}

/**
 * In-memory fixed-window limiter per client IP. Limits are read per request so
 * tests and local runs can override them without reloading the process.
 */
function createRateLimiter({ name, envKey, defaultMax, windowMs }) {
  return function rateLimiter(req, res, next) {
    if (process.env.RATE_LIMIT_DISABLED === 'true') return next();

    const max = Number(process.env[envKey] || defaultMax);
    if (!Number.isFinite(max) || max <= 0) return next();

    const now = Date.now();
    pruneExpired(now);

    const key = `${name}:${clientKey(req)}`;
    let entry = stores.get(key);

    if (!entry || entry.resetAt <= now) {
      entry = { count: 0, resetAt: now + windowMs };
      stores.set(key, entry);
    }

    entry.count += 1;
    const remaining = Math.max(0, max - entry.count);
    const resetSeconds = Math.ceil(entry.resetAt / 1000);

    res.set('X-RateLimit-Limit', String(max));
    res.set('X-RateLimit-Remaining', String(remaining));
    res.set('X-RateLimit-Reset', String(resetSeconds));

    if (entry.count > max) {
      const retryAfter = Math.max(1, Math.ceil((entry.resetAt - now) / 1000));
      res.set('Retry-After', String(retryAfter));
      return res.status(429).json({
        success: false,
        message: `Too many requests. Please wait ${retryAfter} seconds and try again.`
      });
    }

    return next();
  };
}

function resetRateLimiters() {
  stores.clear();
}

module.exports = {
  createRateLimiter,
  resetRateLimiters
};
