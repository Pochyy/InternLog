const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const crypto = require('node:crypto');

process.env.DB_PATH = path.join(os.tmpdir(), `internlog-test-${Date.now()}.db`);
process.env.SEED_DEMO = 'false';
process.env.JWT_SECRET = 'test-secret';
process.env.GEMINI_API_KEY = '';
process.env.APP_TIMEZONE = 'Asia/Manila';

const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const request = require('supertest');
const { app } = require('../src/server');
const { initDB } = require('../src/config/db');
const { computeEstimatedCompletionDate } = require('../src/services/metricsService');

before(async () => {
  await initDB();
});

after(() => {
  if (fs.existsSync(process.env.DB_PATH)) {
    fs.unlinkSync(process.env.DB_PATH);
  }
});

async function registerStudent(email = `student-${crypto.randomUUID()}@test.edu.ph`) {
  const res = await request(app).post('/api/auth/register').send({
    full_name: 'Test Student',
    email,
    password: 'Password123!',
    confirm_password: 'Password123!'
  });
  assert.equal(res.status, 201);
  return res.body.data.token;
}

async function configureProfile(token, overrides = {}) {
  const res = await request(app)
    .put('/api/profile')
    .set('Authorization', `Bearer ${token}`)
    .send({
      company_name: 'Test Company',
      required_hours: 486,
      start_date: '2026-11-03',
      working_days: 'Monday,Tuesday,Wednesday,Thursday,Friday',
      ...overrides
    });
  assert.equal(res.status, 200);
}

test('health endpoint reports an operational API', async () => {
  const res = await request(app).get('/api/health');
  assert.equal(res.status, 200);
  assert.equal(res.body.success, true);
  assert.equal(res.body.status, 'operational');
});

test('forecast consumes actual average hours per working day', () => {
  const result = computeEstimatedCompletionDate({
    startDate: '2026-11-03',
    requiredHours: 16,
    renderedHours: 3,
    averageDailyHours: 3,
    workingDays: ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday'],
    today: '2026-12-02'
  });
  assert.equal(result, '2026-12-08');
});

test('time-in without an OJT profile is rejected', async () => {
  const token = await registerStudent();
  const res = await request(app)
    .post('/api/logs/time-in')
    .set('Authorization', `Bearer ${token}`)
    .send({ log_date: '2026-12-01', time_in: '08:00', break_minutes: 60 });
  assert.equal(res.status, 400);
  assert.match(res.body.message, /profile/i);
});

test('summary without an OJT profile reports profile_configured false', async () => {
  const token = await registerStudent();
  const res = await request(app)
    .get('/api/logs/summary')
    .set('Authorization', `Bearer ${token}`);
  assert.equal(res.status, 200);
  assert.equal(res.body.data.profile_configured, false);
});

test('today returns the current date and active-session state', async () => {
  const token = await registerStudent();
  await configureProfile(token);
  const res = await request(app)
    .get('/api/logs/today')
    .set('Authorization', `Bearer ${token}`);
  assert.equal(res.status, 200);
  assert.match(res.body.data.date, /^\d{4}-\d{2}-\d{2}$/);
  assert.equal(res.body.data.active_session, null);
});

test('future dates and dates before the OJT start are rejected', async () => {
  const token = await registerStudent();
  await configureProfile(token, { start_date: '2026-11-03' });

  const future = await request(app)
    .post('/api/logs/time-in')
    .set('Authorization', `Bearer ${token}`)
    .send({ log_date: '2099-01-01', time_in: '08:00', break_minutes: 60 });
  assert.equal(future.status, 400);

  const beforeStart = await request(app)
    .post('/api/logs/time-in')
    .set('Authorization', `Bearer ${token}`)
    .send({ log_date: '2026-10-01', time_in: '08:00', break_minutes: 60 });
  assert.equal(beforeStart.status, 400);
});

test('invalid break and shift values are rejected', async () => {
  const token = await registerStudent();
  await configureProfile(token);

  const tooMuchBreak = await request(app)
    .post('/api/logs/time-in')
    .set('Authorization', `Bearer ${token}`)
    .send({ log_date: '2026-12-01', time_in: '08:00', break_minutes: 600 });
  assert.equal(tooMuchBreak.status, 400);

  const created = await request(app)
    .post('/api/logs/time-in')
    .set('Authorization', `Bearer ${token}`)
    .send({ log_date: '2026-12-01', time_in: '08:00', break_minutes: 60 });
  const negativeNet = await request(app)
    .put(`/api/logs/${created.body.data.log.log_id}/time-out`)
    .set('Authorization', `Bearer ${token}`)
    .send({ time_out: '09:00' });
  assert.equal(negativeNet.status, 400);
});

test('new log routes require authentication', async () => {
  const logs = await request(app).get('/api/logs');
  assert.equal(logs.status, 401);
});

test('a shift longer than 16 hours is rejected', async () => {
  const token = await registerStudent();
  await configureProfile(token);
  const created = await request(app)
    .post('/api/logs/time-in')
    .set('Authorization', `Bearer ${token}`)
    .send({ log_date: '2026-12-01', time_in: '06:00', break_minutes: 60 });
  const res = await request(app)
    .put(`/api/logs/${created.body.data.log.log_id}/time-out`)
    .set('Authorization', `Bearer ${token}`)
    .send({ time_out: '23:30' });
  assert.equal(res.status, 400);
});

test('time-in creates an in-progress log and time-out computes 8 hours', async () => {
  const token = await registerStudent();
  await configureProfile(token);

  const timeIn = await request(app)
    .post('/api/logs/time-in')
    .set('Authorization', `Bearer ${token}`)
    .send({ log_date: '2026-12-01', time_in: '08:00', break_minutes: 60 });
  assert.equal(timeIn.status, 201);
  assert.equal(timeIn.body.data.log.status, 'in_progress');

  const timeOut = await request(app)
    .put(`/api/logs/${timeIn.body.data.log.log_id}/time-out`)
    .set('Authorization', `Bearer ${token}`)
    .send({ time_out: '17:00' });
  assert.equal(timeOut.status, 200);
  assert.equal(timeOut.body.data.log.hours_rendered, 8);
  assert.equal(timeOut.body.data.metrics.rendered_hours, 8);
});

test('time-out before time-in is rejected', async () => {
  const token = await registerStudent();
  await configureProfile(token);
  const timeIn = await request(app)
    .post('/api/logs/time-in')
    .set('Authorization', `Bearer ${token}`)
    .send({ log_date: '2026-12-01', time_in: '09:00', break_minutes: 60 });
  const res = await request(app)
    .put(`/api/logs/${timeIn.body.data.log.log_id}/time-out`)
    .set('Authorization', `Bearer ${token}`)
    .send({ time_out: '08:00' });
  assert.equal(res.status, 400);
});

test('duplicate date is rejected with 409 after the first log is completed', async () => {
  const token = await registerStudent();
  await configureProfile(token);
  const first = await request(app)
    .post('/api/logs/time-in')
    .set('Authorization', `Bearer ${token}`)
    .send({ log_date: '2026-12-01', time_in: '08:00', break_minutes: 60 });
  await request(app)
    .put(`/api/logs/${first.body.data.log.log_id}/time-out`)
    .set('Authorization', `Bearer ${token}`)
    .send({ time_out: '17:00' });

  const res = await request(app)
    .post('/api/logs/time-in')
    .set('Authorization', `Bearer ${token}`)
    .send({ log_date: '2026-12-01', time_in: '08:00', break_minutes: 60 });
  assert.equal(res.status, 409);
  assert.match(res.body.message, /already exists/i);
  assert.equal(res.body.data.existing_log.log_id, first.body.data.log.log_id);
});

test('a second active session is rejected, including on another date', async () => {
  const token = await registerStudent();
  await configureProfile(token);
  await request(app)
    .post('/api/logs/time-in')
    .set('Authorization', `Bearer ${token}`)
    .send({ log_date: '2026-12-01', time_in: '08:00', break_minutes: 60 });
  const res = await request(app)
    .post('/api/logs/time-in')
    .set('Authorization', `Bearer ${token}`)
    .send({ log_date: '2026-12-02', time_in: '08:00', break_minutes: 60 });
  assert.equal(res.status, 409);
  assert.match(res.body.message, /unfinished|active/i);
});

test('cross-user time-out is blocked', async () => {
  const owner = await registerStudent();
  const other = await registerStudent();
  await configureProfile(owner);
  await configureProfile(other);
  const timeIn = await request(app)
    .post('/api/logs/time-in')
    .set('Authorization', `Bearer ${owner}`)
    .send({ log_date: '2026-12-01', time_in: '08:00', break_minutes: 60 });
  const res = await request(app)
    .put(`/api/logs/${timeIn.body.data.log.log_id}/time-out`)
    .set('Authorization', `Bearer ${other}`)
    .send({ time_out: '17:00' });
  assert.equal(res.status, 404);
});

test('list logs supports date filtering and summary totals', async () => {
  const token = await registerStudent();
  await configureProfile(token);
  const a = await request(app)
    .post('/api/logs/time-in')
    .set('Authorization', `Bearer ${token}`)
    .send({ log_date: '2026-12-01', time_in: '08:00', break_minutes: 60 });
  await request(app)
    .put(`/api/logs/${a.body.data.log.log_id}/time-out`)
    .set('Authorization', `Bearer ${token}`)
    .send({ time_out: '17:00' });

  const res = await request(app)
    .get('/api/logs?from=2026-12-01&to=2026-12-01')
    .set('Authorization', `Bearer ${token}`);
  assert.equal(res.status, 200);
  assert.equal(res.body.data.logs.length, 1);
  assert.equal(res.body.data.summary.rendered_hours, 8);
});

test('editing a completed log recomputes hours', async () => {
  const token = await registerStudent();
  await configureProfile(token);
  const created = await request(app)
    .post('/api/logs/time-in')
    .set('Authorization', `Bearer ${token}`)
    .send({ log_date: '2026-12-01', time_in: '08:00', break_minutes: 60 });
  await request(app)
    .put(`/api/logs/${created.body.data.log.log_id}/time-out`)
    .set('Authorization', `Bearer ${token}`)
    .send({ time_out: '17:00' });
  const res = await request(app)
    .put(`/api/logs/${created.body.data.log.log_id}`)
    .set('Authorization', `Bearer ${token}`)
    .send({ time_out: '18:00', break_minutes: 60 });
  assert.equal(res.status, 200);
  assert.equal(res.body.data.log.hours_rendered, 9);
});

test('deleting a log recomputes the profile cache', async () => {
  const token = await registerStudent();
  await configureProfile(token);
  const created = await request(app)
    .post('/api/logs/time-in')
    .set('Authorization', `Bearer ${token}`)
    .send({ log_date: '2026-12-01', time_in: '08:00', break_minutes: 60 });
  await request(app)
    .put(`/api/logs/${created.body.data.log.log_id}/time-out`)
    .set('Authorization', `Bearer ${token}`)
    .send({ time_out: '17:00' });
  const res = await request(app)
    .delete(`/api/logs/${created.body.data.log.log_id}`)
    .set('Authorization', `Bearer ${token}`);
  assert.equal(res.status, 200);
  assert.equal(res.body.data.metrics.rendered_hours, 0);
});

test('cross-user log reads and writes return 404', async () => {
  const owner = await registerStudent();
  const other = await registerStudent();
  await configureProfile(owner);
  await configureProfile(other);
  const created = await request(app)
    .post('/api/logs/time-in')
    .set('Authorization', `Bearer ${owner}`)
    .send({ log_date: '2026-12-01', time_in: '08:00', break_minutes: 60 });

  const list = await request(app)
    .get('/api/logs')
    .set('Authorization', `Bearer ${other}`);
  assert.equal(list.body.data.logs.length, 0);

  const update = await request(app)
    .put(`/api/logs/${created.body.data.log.log_id}`)
    .set('Authorization', `Bearer ${other}`)
    .send({ time_out: '17:00' });
  assert.equal(update.status, 404);

  const remove = await request(app)
    .delete(`/api/logs/${created.body.data.log.log_id}`)
    .set('Authorization', `Bearer ${other}`);
  assert.equal(remove.status, 404);
});

test('a stale in-progress log can be completed from history and unblocks a new time-in', async () => {
  const token = await registerStudent();
  await configureProfile(token);
  const stale = await request(app)
    .post('/api/logs/time-in')
    .set('Authorization', `Bearer ${token}`)
    .send({ log_date: '2026-12-01', time_in: '08:00', break_minutes: 60 });

  const blocked = await request(app)
    .post('/api/logs/time-in')
    .set('Authorization', `Bearer ${token}`)
    .send({ log_date: '2026-12-02', time_in: '08:00', break_minutes: 60 });
  assert.equal(blocked.status, 409);

  const completed = await request(app)
    .put(`/api/logs/${stale.body.data.log.log_id}`)
    .set('Authorization', `Bearer ${token}`)
    .send({ time_out: '17:00' });
  assert.equal(completed.status, 200);
  assert.equal(completed.body.data.log.status, 'completed');

  const next = await request(app)
    .post('/api/logs/time-in')
    .set('Authorization', `Bearer ${token}`)
    .send({ log_date: '2026-12-02', time_in: '08:00', break_minutes: 60 });
  assert.equal(next.status, 201);
});

test('forecast uses actual average daily hours', async () => {
  const token = await registerStudent();
  await configureProfile(token, { required_hours: 16, start_date: '2026-11-03' });
  const created = await request(app)
    .post('/api/logs/time-in')
    .set('Authorization', `Bearer ${token}`)
    .send({ log_date: '2026-12-01', time_in: '08:00', break_minutes: 60 });
  await request(app)
    .put(`/api/logs/${created.body.data.log.log_id}/time-out`)
    .set('Authorization', `Bearer ${token}`)
    .send({ time_out: '12:00' });

  const res = await request(app)
    .get('/api/logs/summary')
    .set('Authorization', `Bearer ${token}`);
  assert.equal(res.status, 200);
  assert.equal(res.body.data.average_daily_hours, 3);
  assert.equal(res.body.data.remaining_hours, 13);
  assert.ok(res.body.data.estimated_completion_date);
});

test('auth/me returns live rendered hours after a completed log', async () => {
  const token = await registerStudent();
  await configureProfile(token);
  const created = await request(app)
    .post('/api/logs/time-in')
    .set('Authorization', `Bearer ${token}`)
    .send({ log_date: '2026-12-01', time_in: '08:00', break_minutes: 60 });
  await request(app)
    .put(`/api/logs/${created.body.data.log.log_id}/time-out`)
    .set('Authorization', `Bearer ${token}`)
    .send({ time_out: '17:00' });

  const me = await request(app)
    .get('/api/auth/me')
    .set('Authorization', `Bearer ${token}`);
  assert.equal(me.status, 200);
  assert.equal(me.body.data.ojt_profile.rendered_hours, 8);

  const userProfile = await request(app)
    .get('/api/users/profile')
    .set('Authorization', `Bearer ${token}`);
  assert.equal(userProfile.status, 200);
  assert.equal(userProfile.body.data.ojt_profile.rendered_hours, 8);
});

test('profile rejects invalid start dates and working-day names', async () => {
  const token = await registerStudent();
  const badDate = await request(app)
    .put('/api/profile')
    .set('Authorization', `Bearer ${token}`)
    .send({
      company_name: 'Test Company',
      required_hours: 486,
      start_date: '2026-02-30',
      working_days: 'Monday,Tuesday'
    });
  assert.equal(badDate.status, 400);

  const badDays = await request(app)
    .put('/api/profile')
    .set('Authorization', `Bearer ${token}`)
    .send({
      company_name: 'Test Company',
      required_hours: 486,
      start_date: '2026-11-03',
      working_days: 'Funday,Friday'
    });
  assert.equal(badDays.status, 400);
});

test('profile creation after logs recalculates the cache from logs', async () => {
  const token = await registerStudent();
  await configureProfile(token, { required_hours: 20 });
  const created = await request(app)
    .post('/api/logs/time-in')
    .set('Authorization', `Bearer ${token}`)
    .send({ log_date: '2026-12-01', time_in: '08:00', break_minutes: 60 });
  await request(app)
    .put(`/api/logs/${created.body.data.log.log_id}/time-out`)
    .set('Authorization', `Bearer ${token}`)
    .send({ time_out: '17:00' });

  const profile = await request(app)
    .put('/api/profile')
    .set('Authorization', `Bearer ${token}`)
    .send({
      company_name: 'Updated Company',
      required_hours: 40,
      start_date: '2026-11-03',
      working_days: 'Monday,Tuesday,Wednesday,Thursday,Friday'
    });
  assert.equal(profile.status, 200);
  assert.equal(profile.body.data.metrics.rendered_hours, 8);
});

test('journal routes require authentication', async () => {
  const res = await request(app).get('/api/journals');
  assert.equal(res.status, 401);
});

test('journal CRUD and duplicate-date protection work', async () => {
  const token = await registerStudent();
  const create = await request(app)
    .post('/api/journals')
    .set('Authorization', `Bearer ${token}`)
    .send({
      entry_date: '2026-12-01',
      raw_notes: 'Fixed a login bug and reviewed server logs.',
      skills_learned: 'Debugging',
      challenges_encountered: 'Intermittent sessions',
      ai_assisted: true
    });
  assert.equal(create.status, 201);
  assert.equal(create.body.data.journal.entry_date, '2026-12-01');
  assert.equal(create.body.data.journal.ai_assisted, true);

  const duplicate = await request(app)
    .post('/api/journals')
    .set('Authorization', `Bearer ${token}`)
    .send({
      entry_date: '2026-12-01',
      raw_notes: 'A second entry for the same date.'
    });
  assert.equal(duplicate.status, 409);

  const update = await request(app)
    .put(`/api/journals/${create.body.data.journal.journal_id}`)
    .set('Authorization', `Bearer ${token}`)
    .send({ polished_content: 'Polished entry text.' });
  assert.equal(update.status, 200);
  assert.equal(update.body.data.journal.polished_content, 'Polished entry text.');

  const search = await request(app)
    .get('/api/journals?q=Polished&from=2026-12-01&to=2026-12-01')
    .set('Authorization', `Bearer ${token}`);
  assert.equal(search.status, 200);
  assert.equal(search.body.data.journals.length, 1);

  const remove = await request(app)
    .delete(`/api/journals/${create.body.data.journal.journal_id}`)
    .set('Authorization', `Bearer ${token}`);
  assert.equal(remove.status, 200);
});

test('journal text limits and future dates are rejected', async () => {
  const token = await registerStudent();
  const short = await request(app)
    .post('/api/journals')
    .set('Authorization', `Bearer ${token}`)
    .send({ entry_date: '2026-12-01', raw_notes: 'short' });
  assert.equal(short.status, 400);

  const future = await request(app)
    .post('/api/journals')
    .set('Authorization', `Bearer ${token}`)
    .send({ entry_date: '2099-01-01', raw_notes: 'A valid length note for the future date.' });
  assert.equal(future.status, 400);
});

test('cross-user journal access returns 404', async () => {
  const owner = await registerStudent();
  const other = await registerStudent();
  const created = await request(app)
    .post('/api/journals')
    .set('Authorization', `Bearer ${owner}`)
    .send({ entry_date: '2026-12-01', raw_notes: 'Owner notes for the day.' });

  const read = await request(app)
    .get(`/api/journals/${created.body.data.journal.journal_id}`)
    .set('Authorization', `Bearer ${other}`);
  assert.equal(read.status, 404);

  const remove = await request(app)
    .delete(`/api/journals/${created.body.data.journal.journal_id}`)
    .set('Authorization', `Bearer ${other}`);
  assert.equal(remove.status, 404);
});

test('AI polish without a key returns a controlled 503 and writes nothing', async () => {
  const token = await registerStudent();
  const before = await request(app)
    .get('/api/journals')
    .set('Authorization', `Bearer ${token}`);

  const res = await request(app)
    .post('/api/journals/ai-polish')
    .set('Authorization', `Bearer ${token}`)
    .send({
      entry_date: '2026-12-01',
      raw_notes: 'Fixed a login bug and reviewed server logs.'
    });
  assert.equal(res.status, 503);

  const after = await request(app)
    .get('/api/journals')
    .set('Authorization', `Bearer ${token}`);
  assert.equal(after.body.data.journals.length, before.body.data.journals.length);
});

test('AI polish with a mocked Gemini failure returns a controlled error and writes nothing', async () => {
  const http = require('node:http');
  const mock = http.createServer((req, res) => {
    res.writeHead(500, { 'Content-Type': 'application/json' });
    res.end(JSON.stringify({ error: { message: 'upstream failure' } }));
  });
  await new Promise((resolve) => mock.listen(0, '127.0.0.1', resolve));
  const port = mock.address().port;
  process.env.GEMINI_API_KEY = 'test-key';
  process.env.GEMINI_API_BASE_URL = `http://127.0.0.1:${port}`;

  try {
    const token = await registerStudent();
    const res = await request(app)
      .post('/api/journals/ai-polish')
      .set('Authorization', `Bearer ${token}`)
      .send({
        entry_date: '2026-12-01',
        raw_notes: 'Fixed a login bug and reviewed server logs.'
      });
    assert.equal(res.status, 502);

    const list = await request(app)
      .get('/api/journals')
      .set('Authorization', `Bearer ${token}`);
    assert.equal(list.body.data.journals.length, 0);
  } finally {
    process.env.GEMINI_API_KEY = '';
    delete process.env.GEMINI_API_BASE_URL;
    await new Promise((resolve) => mock.close(resolve));
  }
});

test('AI polish with a mocked Gemini response returns a draft and writes nothing', async () => {
  const http = require('node:http');
  const mock = http.createServer((req, res) => {
    res.writeHead(200, { 'Content-Type': 'application/json' });
    res.end(JSON.stringify({
      candidates: [{ content: { parts: [{ text: 'Today I resolved a login issue.' }] } }]
    }));
  });
  await new Promise((resolve) => mock.listen(0, '127.0.0.1', resolve));
  const port = mock.address().port;
  process.env.GEMINI_API_KEY = 'test-key';
  process.env.GEMINI_API_BASE_URL = `http://127.0.0.1:${port}`;

  try {
    const token = await registerStudent();
    const res = await request(app)
      .post('/api/journals/ai-polish')
      .set('Authorization', `Bearer ${token}`)
      .send({
        entry_date: '2026-12-01',
        raw_notes: 'Fixed a login bug and reviewed server logs.'
      });
    assert.equal(res.status, 200);
    assert.equal(res.body.data.draft, 'Today I resolved a login issue.');
    assert.equal(res.body.data.persisted, false);

    const list = await request(app)
      .get('/api/journals')
      .set('Authorization', `Bearer ${token}`);
    assert.equal(list.body.data.journals.length, 0);
  } finally {
    process.env.GEMINI_API_KEY = '';
    delete process.env.GEMINI_API_BASE_URL;
    await new Promise((resolve) => mock.close(resolve));
  }
});
