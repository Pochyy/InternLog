const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const crypto = require('node:crypto');

process.env.DB_PATH = path.join(os.tmpdir(), `internlog-hardening-${Date.now()}.db`);
process.env.SEED_DEMO = 'false';
process.env.JWT_SECRET = 'test-secret';
process.env.APP_TIMEZONE = 'Asia/Manila';
process.env.GEMINI_API_KEY = '';
process.env.CORS_ORIGINS = 'http://allowed.example';
process.env.AUTH_RATE_LIMIT_MAX = '100';
process.env.GLOBAL_RATE_LIMIT_MAX = '10000';

const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const request = require('supertest');
const { app } = require('../src/server');
const { initDB, queryOne, execute, transaction } = require('../src/config/db');
const { getDateInTimeZone, getWeekStart, addDays } = require('../src/utils/dateTime');
const { resetRateLimiters } = require('../src/middleware/rateLimit');
const {
  acquireSchedulerLock,
  releaseSchedulerLock,
  cleanupExpiredSchedulerLocks
} = require('../src/services/schedulerLockService');
const { cleanupRevokedTokens } = require('../src/services/tokenCleanupService');

const TODAY = getDateInTimeZone(new Date(), 'Asia/Manila');
const CURRENT_WEEK_START = getWeekStart(TODAY);
const PROFILE_START = addDays(CURRENT_WEEK_START, -21);
const LOG_DATE_ONE = addDays(CURRENT_WEEK_START, -7);
const LOG_DATE_TWO = addDays(CURRENT_WEEK_START, -6);

const LOCK_DIR = path.join(path.dirname(process.env.DB_PATH), '.internlog-scheduler-locks');

before(async () => {
  await initDB();
});

after(() => {
  if (fs.existsSync(process.env.DB_PATH)) {
    fs.unlinkSync(process.env.DB_PATH);
  }
});

async function registerStudent(email) {
  const res = await request(app).post('/api/auth/register').send({
    full_name: 'Hardening Student',
    email,
    password: 'Password123!',
    confirm_password: 'Password123!'
  });
  assert.equal(res.status, 201);
  return { token: res.body.data.token, userId: res.body.data.user.user_id, email };
}

async function configureProfile(token) {
  const res = await request(app)
    .put('/api/profile')
    .set('Authorization', `Bearer ${token}`)
    .send({
      company_name: 'Hardening Company',
      required_hours: 486,
      start_date: PROFILE_START,
      working_days: 'Monday,Tuesday,Wednesday,Thursday,Friday'
    });
  assert.equal(res.status, 200);
}

test('CORS allows configured origins and omits headers for others', async () => {
  const allowed = await request(app).get('/api/health').set('Origin', 'http://allowed.example');
  assert.equal(allowed.status, 200);
  assert.equal(allowed.headers['access-control-allow-origin'], 'http://allowed.example');

  const denied = await request(app).get('/api/health').set('Origin', 'http://evil.example');
  assert.equal(denied.status, 200);
  assert.equal(denied.headers['access-control-allow-origin'], undefined);
});

test('auth rate limiting returns 429 after the configured limit', async () => {
  resetRateLimiters();
  process.env.AUTH_RATE_LIMIT_MAX = '2';

  try {
    const first = await request(app)
      .post('/api/auth/login')
      .send({ email: 'missing@test.edu.ph', password: 'WrongPassword!' });
    const second = await request(app)
      .post('/api/auth/login')
      .send({ email: 'missing@test.edu.ph', password: 'WrongPassword!' });
    const third = await request(app)
      .post('/api/auth/login')
      .send({ email: 'missing@test.edu.ph', password: 'WrongPassword!' });

    assert.ok(first.status < 429);
    assert.ok(second.status < 429);
    assert.equal(third.status, 429);
    assert.ok(third.headers['retry-after']);
  } finally {
    process.env.AUTH_RATE_LIMIT_MAX = '100';
    resetRateLimiters();
  }
});

test('changing a password revokes every older token', async () => {
  const student = await registerStudent('hardening.change@test.edu.ph');

  const changed = await request(app)
    .put('/api/auth/change-password')
    .set('Authorization', `Bearer ${student.token}`)
    .send({
      current_password: 'Password123!',
      new_password: 'Password456!',
      confirm_password: 'Password456!'
    });
  assert.equal(changed.status, 200);

  const rotatedToken = changed.body.data.token;
  assert.ok(rotatedToken);

  const oldToken = await request(app)
    .get('/api/auth/me')
    .set('Authorization', `Bearer ${student.token}`);
  assert.equal(oldToken.status, 401);

  const newToken = await request(app)
    .get('/api/auth/me')
    .set('Authorization', `Bearer ${rotatedToken}`);
  assert.equal(newToken.status, 200);
});

test('resetting a password revokes all active sessions', async () => {
  const student = await registerStudent('hardening.reset@test.edu.ph');

  const forgot = await request(app)
    .post('/api/auth/forgot-password')
    .send({ email: student.email });
  assert.equal(forgot.status, 200);

  const resetToken = forgot.body.data.dev_reset.reset_token;
  const reset = await request(app).post('/api/auth/reset-password').send({
    token: resetToken,
    new_password: 'FreshPassword123!',
    confirm_password: 'FreshPassword123!'
  });
  assert.equal(reset.status, 200);

  const staleSession = await request(app)
    .get('/api/auth/me')
    .set('Authorization', `Bearer ${student.token}`);
  assert.equal(staleSession.status, 401);

  const login = await request(app)
    .post('/api/auth/login')
    .send({ email: student.email, password: 'FreshPassword123!' });
  assert.equal(login.status, 200);
});

test('expired revoked tokens are pruned and live ones retained', async () => {
  const now = new Date();
  execute('INSERT INTO revoked_tokens (token, revoked_at, expires_at) VALUES (?, ?, ?)', [
    'expired-cleanup-token',
    now.toISOString(),
    new Date(now.getTime() - 1000).toISOString()
  ]);
  execute('INSERT INTO revoked_tokens (token, revoked_at, expires_at) VALUES (?, ?, ?)', [
    'live-cleanup-token',
    now.toISOString(),
    new Date(now.getTime() + 60 * 60 * 1000).toISOString()
  ]);

  const removed = cleanupRevokedTokens(now);

  assert.ok(removed.expired >= 1);
  assert.equal(
    queryOne('SELECT token FROM revoked_tokens WHERE token = ?', ['expired-cleanup-token']),
    null
  );
  assert.ok(queryOne('SELECT token FROM revoked_tokens WHERE token = ?', ['live-cleanup-token']));

  execute('DELETE FROM revoked_tokens WHERE token = ?', ['live-cleanup-token']);
});

test('transactions roll back together and commit together', () => {
  const countRevoked = () =>
    Number(queryOne('SELECT COUNT(*) AS count FROM revoked_tokens').count || 0);

  const beforeCount = countRevoked();
  assert.throws(() =>
    transaction(() => {
      execute('INSERT INTO revoked_tokens (token, revoked_at, expires_at) VALUES (?, ?, ?)', [
        'rollback-token',
        new Date().toISOString(),
        new Date(Date.now() + 60000).toISOString()
      ]);
      throw new Error('force rollback');
    })
  );
  assert.equal(countRevoked(), beforeCount);
  assert.equal(queryOne('SELECT token FROM revoked_tokens WHERE token = ?', ['rollback-token']), null);

  transaction(() => {
    execute('INSERT INTO revoked_tokens (token, revoked_at, expires_at) VALUES (?, ?, ?)', [
      'commit-token',
      new Date().toISOString(),
      new Date(Date.now() + 60000).toISOString()
    ]);
  });
  assert.equal(countRevoked(), beforeCount + 1);

  execute('DELETE FROM revoked_tokens WHERE token = ?', ['commit-token']);
  assert.equal(countRevoked(), beforeCount);
});

test('scheduler lock is exclusive and recoverable after expiry', () => {
  assert.equal(acquireSchedulerLock('hardening-lock'), true);
  assert.equal(acquireSchedulerLock('hardening-lock'), false);

  assert.equal(releaseSchedulerLock('hardening-lock'), true);
  assert.equal(acquireSchedulerLock('hardening-lock'), true);
  releaseSchedulerLock('hardening-lock');

  fs.mkdirSync(LOCK_DIR, { recursive: true });
  fs.writeFileSync(
    path.join(LOCK_DIR, 'expired-lock.lock'),
    JSON.stringify({
      ownerId: 'other-process',
      acquiredAt: new Date(0).toISOString(),
      expiresAt: Date.now() - 1000
    })
  );

  assert.equal(acquireSchedulerLock('expired-lock'), true);
  releaseSchedulerLock('expired-lock');
  cleanupExpiredSchedulerLocks();
});

test('list endpoints paginate with metadata and reject invalid limits', async () => {
  const email = `hardening.pages.${crypto.randomUUID()}@test.edu.ph`;
  const student = await registerStudent(email);
  await configureProfile(student.token);

  for (const logDate of [LOG_DATE_ONE, LOG_DATE_TWO]) {
    const timeIn = await request(app)
      .post('/api/logs/time-in')
      .set('Authorization', `Bearer ${student.token}`)
      .send({ log_date: logDate, time_in: '08:00', break_minutes: 60 });
    assert.equal(timeIn.status, 201);

    const timeOut = await request(app)
      .put(`/api/logs/${timeIn.body.data.log.log_id}/time-out`)
      .set('Authorization', `Bearer ${student.token}`)
      .send({ time_out: '17:00' });
    assert.equal(timeOut.status, 200);
  }

  for (const entryDate of [LOG_DATE_ONE, LOG_DATE_TWO]) {
    const journal = await request(app)
      .post('/api/journals')
      .set('Authorization', `Bearer ${student.token}`)
      .send({
        entry_date: entryDate,
        raw_notes: 'Hardening pagination journal entry with enough text.'
      });
    assert.equal(journal.status, 201);
  }

  const logs = await request(app)
    .get('/api/logs?limit=1&page=2')
    .set('Authorization', `Bearer ${student.token}`);
  assert.equal(logs.status, 200);
  assert.equal(logs.body.data.logs.length, 1);
  assert.equal(logs.body.data.pagination.total, 2);
  assert.equal(logs.body.data.pagination.total_pages, 2);
  assert.equal(logs.body.data.pagination.has_more, false);

  const journals = await request(app)
    .get('/api/journals?limit=1&page=1')
    .set('Authorization', `Bearer ${student.token}`);
  assert.equal(journals.status, 200);
  assert.equal(journals.body.data.journals.length, 1);
  assert.equal(journals.body.data.pagination.total, 2);
  assert.equal(journals.body.data.pagination.has_more, true);

  const weeks = await request(app)
    .get('/api/reports/weeks?limit=1&page=2')
    .set('Authorization', `Bearer ${student.token}`);
  assert.equal(weeks.status, 200);
  assert.equal(weeks.body.data.weeks.length, 1);
  assert.ok(weeks.body.data.pagination.total >= 4);

  const invalid = await request(app)
    .get('/api/logs?limit=0')
    .set('Authorization', `Bearer ${student.token}`);
  assert.equal(invalid.status, 400);
});
