const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');

process.env.DB_PATH = path.join(os.tmpdir(), `internlog-seed-${Date.now()}.db`);
process.env.SEED_DEMO = 'true';
process.env.JWT_SECRET = 'seed-test-secret';
process.env.GEMINI_API_KEY = '';
process.env.APP_TIMEZONE = 'Asia/Manila';

const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const { initDB, queryOne } = require('../src/config/db');

before(async () => {
  await initDB();
});

after(() => {
  if (fs.existsSync(process.env.DB_PATH)) {
    fs.unlinkSync(process.env.DB_PATH);
  }
});

test('demo seed creates 15 logs, 120 hours, 3 journals, and a synchronized profile cache', () => {
  const demo = queryOne('SELECT user_id FROM users WHERE LOWER(email) = ?', [
    'student.demo@internlog.edu.ph'
  ]);
  assert.ok(demo?.user_id);

  const logs = queryOne(
    `SELECT COUNT(*) AS count, COALESCE(SUM(rendered_minutes), 0) AS minutes
     FROM daily_time_logs
     WHERE user_id = ? AND status = 'completed'`,
    [demo.user_id]
  );
  assert.equal(Number(logs.count), 15);
  assert.equal(Number(logs.minutes), 15 * 8 * 60);

  const journals = queryOne('SELECT COUNT(*) AS count FROM journal_entries WHERE user_id = ?', [
    demo.user_id
  ]);
  assert.equal(Number(journals.count), 3);

  const profile = queryOne(
    'SELECT rendered_hours, estimated_completion_date FROM ojt_profiles WHERE user_id = ?',
    [demo.user_id]
  );
  assert.equal(Number(profile.rendered_hours), 120);
  assert.ok(profile.estimated_completion_date);
});
