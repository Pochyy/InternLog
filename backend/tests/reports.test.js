const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const http = require('node:http');

process.env.DB_PATH = path.join(os.tmpdir(), `internlog-reports-${Date.now()}.db`);
process.env.SEED_DEMO = 'false';
process.env.JWT_SECRET = 'test-secret';
process.env.GEMINI_API_KEY = '';
process.env.APP_TIMEZONE = 'Asia/Manila';

const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const request = require('supertest');
const { app } = require('../src/server');
const { initDB, queryOne, queryAll } = require('../src/config/db');
const { getDateInTimeZone, getWeekStart, addDays } = require('../src/utils/dateTime');

const TEST_TIMEZONE = 'Asia/Manila';
const today = getDateInTimeZone(new Date(), TEST_TIMEZONE);
const currentWeekStart = getWeekStart(today);
const weekStart = addDays(currentWeekStart, -14);
const weekEnd = addDays(weekStart, 6);

let mockServer = null;
let mockPort = 0;
let authToken = '';
let secondToken = '';
let secondUserId = '';
let userId = '';
let reportId = '';

function binaryParser(res, callback) {
  res.setEncoding('binary');
  res.data = '';
  res.on('data', (chunk) => {
    res.data += chunk;
  });
  res.on('end', () => callback(null, Buffer.from(res.data, 'binary')));
}

before(async () => {
  mockServer = http.createServer((req, res) => {
    res.writeHead(200, { 'Content-Type': 'application/json' });
    res.end(
      JSON.stringify({
        candidates: [{ content: { parts: [{ text: 'Draft weekly summary for testing.' }] } }]
      })
    );
  });

  await new Promise((resolve) => {
    mockServer.listen(0, '127.0.0.1', () => {
      mockPort = mockServer.address().port;
      resolve();
    });
  });

  await initDB();

  const registerA = await request(app).post('/api/auth/register').send({
    full_name: 'Weekly Report Student',
    email: 'reports.student@test.edu.ph',
    password: 'Password123!',
    confirm_password: 'Password123!'
  });
  assert.equal(registerA.status, 201);
  authToken = registerA.body.data.token;
  userId = registerA.body.data.user.user_id;

  const profile = await request(app)
    .put('/api/profile')
    .set('Authorization', `Bearer ${authToken}`)
    .send({
      company_name: 'Weekly Reports Company',
      required_hours: 486,
      start_date: weekStart,
      working_days: 'Monday,Tuesday,Wednesday,Thursday,Friday'
    });
  assert.equal(profile.status, 200);

  for (const logDate of [weekStart, addDays(weekStart, 1)]) {
    const timeIn = await request(app)
      .post('/api/logs/time-in')
      .set('Authorization', `Bearer ${authToken}`)
      .send({ log_date: logDate, time_in: '08:00', break_minutes: 60 });
    assert.equal(timeIn.status, 201);

    const timeOut = await request(app)
      .put(`/api/logs/${timeIn.body.data.log.log_id}/time-out`)
      .set('Authorization', `Bearer ${authToken}`)
      .send({ time_out: '17:00' });
    assert.equal(timeOut.status, 200);
  }

  const journal = await request(app)
    .post('/api/journals')
    .set('Authorization', `Bearer ${authToken}`)
    .send({
      entry_date: weekStart,
      raw_notes: 'Reviewed the onboarding checklist and configured the development environment.'
    });
  assert.equal(journal.status, 201);

  const registerB = await request(app).post('/api/auth/register').send({
    full_name: 'Other Report Student',
    email: 'reports.other@test.edu.ph',
    password: 'Password123!',
    confirm_password: 'Password123!'
  });
  assert.equal(registerB.status, 201);
  secondToken = registerB.body.data.token;
  secondUserId = registerB.body.data.user.user_id;

  const profileB = await request(app)
    .put('/api/profile')
    .set('Authorization', `Bearer ${secondToken}`)
    .send({
      company_name: 'Other Company',
      required_hours: 486,
      start_date: weekStart,
      working_days: 'Monday,Tuesday,Wednesday,Thursday,Friday'
    });
  assert.equal(profileB.status, 200);
});

after(async () => {
  if (mockServer) {
    await new Promise((resolve) => mockServer.close(resolve));
  }
  if (fs.existsSync(process.env.DB_PATH)) {
    fs.unlinkSync(process.env.DB_PATH);
  }
});

test('weeks list exposes the OJT week blocks with totals', async () => {
  const res = await request(app)
    .get('/api/reports/weeks')
    .set('Authorization', `Bearer ${authToken}`);

  assert.equal(res.status, 200);
  assert.equal(res.body.success, true);
  const { weeks, current_week_start: currentWeek } = res.body.data;
  assert.ok(weeks.length >= 3);
  assert.equal(currentWeek, currentWeekStart);

  const firstWeek = weeks.find((week) => week.week_start === weekStart);
  assert.ok(firstWeek);
  assert.equal(firstWeek.week_number, 1);
  assert.equal(firstWeek.week_end, weekEnd);
  assert.equal(firstWeek.total_minutes, 960);
  assert.equal(firstWeek.total_hours, 16);
  assert.equal(firstWeek.has_saved_report, false);
  assert.equal(firstWeek.report_id, null);
});

test('weekly detail lists daily rows, journal excerpts, and student metadata', async () => {
  const res = await request(app)
    .get(`/api/reports/weekly?week_start=${weekStart}`)
    .set('Authorization', `Bearer ${authToken}`);

  assert.equal(res.status, 200);
  assert.equal(res.body.data.total_minutes, 960);
  assert.equal(res.body.data.total_hours, 16);
  assert.equal(res.body.data.daily_rows.length, 2);
  assert.ok(res.body.data.journal_excerpts.length >= 1);
  assert.ok(res.body.data.journal_excerpts[0].excerpt.length > 0);
  assert.equal(res.body.data.daily_rows[0].journal_id, res.body.data.journal_excerpts[0].journal_id);
  assert.equal(res.body.data.saved_report, null);
  assert.equal(res.body.data.student.email, 'reports.student@test.edu.ph');
  assert.equal(res.body.data.ojt_profile.company_name, 'Weekly Reports Company');
  assert.equal(res.body.data.ojt_profile.required_hours, 486);
});

test('invalid week selections are rejected', async () => {
  const badDate = await request(app)
    .get('/api/reports/weekly?week_start=2026-13-01')
    .set('Authorization', `Bearer ${authToken}`);
  assert.equal(badDate.status, 400);

  const notMonday = await request(app)
    .get(`/api/reports/weekly?week_start=${addDays(weekStart, 1)}`)
    .set('Authorization', `Bearer ${authToken}`);
  assert.equal(notMonday.status, 400);
  assert.match(notMonday.body.message, /Monday/);

  const beforeStart = await request(app)
    .get(`/api/reports/weekly?week_start=${addDays(weekStart, -7)}`)
    .set('Authorization', `Bearer ${authToken}`);
  assert.equal(beforeStart.status, 400);

  const missing = await request(app)
    .get('/api/reports/weekly')
    .set('Authorization', `Bearer ${authToken}`);
  assert.equal(missing.status, 400);
  assert.match(missing.body.message, /week_start is required/);
});

test('report endpoints require authentication', async () => {
  const weeks = await request(app).get('/api/reports/weeks');
  assert.equal(weeks.status, 401);

  const detail = await request(app).get(`/api/reports/weekly?week_start=${weekStart}`);
  assert.equal(detail.status, 401);
});

test('AI weekly summary returns an unpersisted draft from the provider', async () => {
  process.env.GEMINI_API_BASE_URL = `http://127.0.0.1:${mockPort}`;
  process.env.GEMINI_API_KEY = 'test-key';
  process.env.GEMINI_MODEL = 'gemini-test';

  try {
    const res = await request(app)
      .post('/api/reports/weekly/summarize')
      .set('Authorization', `Bearer ${authToken}`)
      .send({ week_start: weekStart });

    assert.equal(res.status, 200);
    assert.equal(res.body.data.draft, 'Draft weekly summary for testing.');
    assert.equal(res.body.data.model, 'gemini-test');
    assert.equal(res.body.data.persisted, false);

    const detail = await request(app)
      .get(`/api/reports/weekly?week_start=${weekStart}`)
      .set('Authorization', `Bearer ${authToken}`);
    assert.equal(detail.body.data.saved_report, null);
  } finally {
    process.env.GEMINI_API_KEY = '';
    delete process.env.GEMINI_MODEL;
    delete process.env.GEMINI_API_BASE_URL;
  }
});

test('saving a weekly report is idempotent per week', async () => {
  const created = await request(app)
    .post('/api/reports/weekly')
    .set('Authorization', `Bearer ${authToken}`)
    .send({ week_start: weekStart, summary: 'First summary' });

  assert.equal(created.status, 201);
  reportId = created.body.data.report.report_id;
  assert.ok(reportId);
  assert.equal(created.body.data.report.total_minutes, 960);

  const detail = await request(app)
    .get(`/api/reports/weekly?week_start=${weekStart}`)
    .set('Authorization', `Bearer ${authToken}`);
  assert.equal(detail.body.data.saved_report.summary, 'First summary');

  const weeks = await request(app)
    .get('/api/reports/weeks')
    .set('Authorization', `Bearer ${authToken}`);
  const firstWeek = weeks.body.data.weeks.find((week) => week.week_start === weekStart);
  assert.equal(firstWeek.has_saved_report, true);
  assert.equal(firstWeek.report_id, reportId);

  const duplicate = await request(app)
    .post('/api/reports/weekly')
    .set('Authorization', `Bearer ${authToken}`)
    .send({ week_start: weekStart, summary: 'Updated summary' });
  assert.equal(duplicate.status, 200);
  assert.equal(duplicate.body.data.report.report_id, reportId);

  const refreshed = await request(app)
    .get(`/api/reports/weekly?week_start=${weekStart}`)
    .set('Authorization', `Bearer ${authToken}`);
  assert.equal(refreshed.body.data.saved_report.summary, 'Updated summary');

  const count = queryOne(
    'SELECT COUNT(*) AS count FROM weekly_reports WHERE user_id = ? AND week_start = ?',
    [userId, weekStart]
  );
  assert.equal(Number(count.count), 1);
});

test('updating a saved report rejects changing the week', async () => {
  const updated = await request(app)
    .put(`/api/reports/weekly/${reportId}`)
    .set('Authorization', `Bearer ${authToken}`)
    .send({ summary: 'Edited summary' });
  assert.equal(updated.status, 200);
  assert.equal(updated.body.data.report.summary, 'Edited summary');

  const moved = await request(app)
    .put(`/api/reports/weekly/${reportId}`)
    .set('Authorization', `Bearer ${authToken}`)
    .send({ summary: 'Edited again', week_start: addDays(weekStart, 7) });
  assert.equal(moved.status, 400);
  assert.match(moved.body.message, /cannot be changed/);
});

test('summary length limits are enforced', async () => {
  const tooLong = await request(app)
    .post('/api/reports/weekly')
    .set('Authorization', `Bearer ${authToken}`)
    .send({ week_start: weekStart, summary: 'x'.repeat(5001) });
  assert.equal(tooLong.status, 400);

  const empty = await request(app)
    .post('/api/reports/weekly')
    .set('Authorization', `Bearer ${authToken}`)
    .send({ week_start: weekStart, summary: '   ' });
  assert.equal(empty.status, 400);
});

test('PDF download returns a real PDF for the owner', async () => {
  const res = await request(app)
    .get(`/api/reports/weekly/${reportId}/pdf`)
    .set('Authorization', `Bearer ${authToken}`)
    .buffer(true)
    .parse(binaryParser);

  assert.equal(res.status, 200);
  assert.match(res.headers['content-type'], /application\/pdf/);
  assert.match(res.headers['content-disposition'], /\.pdf/);
  assert.ok(Buffer.isBuffer(res.body));
  assert.ok(res.body.length > 1500);
  assert.equal(res.body.subarray(0, 4).toString(), '%PDF');
});

test('reports are scoped to the authenticated student', async () => {
  const update = await request(app)
    .put(`/api/reports/weekly/${reportId}`)
    .set('Authorization', `Bearer ${secondToken}`)
    .send({ summary: 'Hijacked summary' });
  assert.equal(update.status, 404);

  const pdf = await request(app)
    .get(`/api/reports/weekly/${reportId}/pdf`)
    .set('Authorization', `Bearer ${secondToken}`);
  assert.equal(pdf.status, 404);

  const weeks = await request(app)
    .get('/api/reports/weeks')
    .set('Authorization', `Bearer ${secondToken}`);
  assert.equal(weeks.status, 200);
  const visible = weeks.body.data.weeks.filter((week) => week.report_id === reportId);
  assert.equal(visible.length, 0);
  const saved = queryAll(
    'SELECT report_id FROM weekly_reports WHERE user_id = ? AND week_start = ?',
    [secondUserId, weekStart]
  );
  assert.equal(saved.length, 0);
});
