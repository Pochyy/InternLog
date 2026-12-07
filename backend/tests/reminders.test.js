const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const http = require('node:http');
const crypto = require('node:crypto');

process.env.DB_PATH = path.join(os.tmpdir(), `internlog-reminders-${Date.now()}.db`);
process.env.SEED_DEMO = 'false';
process.env.JWT_SECRET = 'test-secret';
process.env.APP_TIMEZONE = 'Asia/Manila';
process.env.ENABLE_REMINDERS = 'true';
process.env.BREVO_API_KEY = 'test-brevo-key';
process.env.BREVO_SENDER_EMAIL = 'sender@test.example';
process.env.BREVO_SENDER_NAME = 'InternLog';
process.env.APP_BASE_URL = 'http://localhost:5173';

const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const request = require('supertest');
const { app } = require('../src/server');
const { initDB, queryOne } = require('../src/config/db');
const { getDateInTimeZone, getDayName, getWeekStart, addDays } = require('../src/utils/dateTime');
const {
  runUnloggedDayReminders,
  runPendingWeeklyReportReminders
} = require('../src/services/reminderService');
const { sendEmail } = require('../src/services/emailService');

const TEST_TIMEZONE = 'Asia/Manila';
const today = getDateInTimeZone(new Date(), TEST_TIMEZONE);
const currentWeekStart = getWeekStart(today);
const lastWeekStart = addDays(currentWeekStart, -7);
const lastWeekFriday = addDays(lastWeekStart, 4);

let brevoServer = null;
let brevoRequests = [];
let brevoMode = 'ok';

let primary = null;
let failedStudent = null;
let weeklyStudent = null;
let emptyStudent = null;

before(async () => {
  brevoServer = http.createServer((req, res) => {
    let raw = '';
    req.on('data', (chunk) => {
      raw += chunk;
    });
    req.on('end', () => {
      let parsed = null;
      try {
        parsed = JSON.parse(raw);
      } catch {
        parsed = null;
      }

      brevoRequests.push({ url: req.url, headers: req.headers, body: parsed });

      if (brevoMode === 'fail') {
        res.writeHead(500, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify({ code: 'internal_error', message: 'mock failure' }));
        return;
      }

      res.writeHead(201, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify({ messageId: 'mock-message-1' }));
    });
  });

  await new Promise((resolve) => {
    brevoServer.listen(0, '127.0.0.1', () => {
      process.env.BREVO_API_BASE_URL = `http://127.0.0.1:${brevoServer.address().port}/v3`;
      resolve();
    });
  });

  await initDB();
  primary = await registerStudent('reminder.primary@test.edu.ph');
  await configureProfile(primary.token, {
    start_date: addDays(today, -30),
    working_days: getDayName(today)
  });
});

after(async () => {
  if (brevoServer) {
    await new Promise((resolve) => brevoServer.close(resolve));
  }
  if (fs.existsSync(process.env.DB_PATH)) {
    fs.unlinkSync(process.env.DB_PATH);
  }
});

async function registerStudent(email = `student-${crypto.randomUUID()}@test.edu.ph`) {
  const res = await request(app).post('/api/auth/register').send({
    full_name: `Reminder Student ${email.split('@')[0]}`,
    email,
    password: 'Password123!',
    confirm_password: 'Password123!'
  });
  assert.equal(res.status, 201);
  return { token: res.body.data.token, userId: res.body.data.user.user_id, email };
}

async function configureProfile(token, overrides = {}) {
  const res = await request(app)
    .put('/api/profile')
    .set('Authorization', `Bearer ${token}`)
    .send({
      company_name: 'Reminder Test Company',
      required_hours: 486,
      start_date: addDays(today, -30),
      working_days: 'Monday,Tuesday,Wednesday,Thursday,Friday',
      ...overrides
    });
  assert.equal(res.status, 200);
}

async function completeLog(token, logDate) {
  const timeIn = await request(app)
    .post('/api/logs/time-in')
    .set('Authorization', `Bearer ${token}`)
    .send({ log_date: logDate, time_in: '08:00', break_minutes: 60 });
  assert.equal(timeIn.status, 201);

  const timeOut = await request(app)
    .put(`/api/logs/${timeIn.body.data.log.log_id}/time-out`)
    .set('Authorization', `Bearer ${token}`)
    .send({ time_out: '17:00' });
  assert.equal(timeOut.status, 200);
}

test('unlogged-day reminder is sent once with provider message id', async () => {
  const result = await runUnloggedDayReminders({ today });

  assert.equal(result.sent, 1);
  assert.equal(result.failed, 0);
  assert.equal(brevoRequests.length, 1);

  const payload = brevoRequests[0].body;
  assert.equal(payload.sender.email, 'sender@test.example');
  assert.equal(payload.sender.name, 'InternLog');
  assert.equal(payload.to[0].email, primary.email);
  assert.match(payload.subject, new RegExp(today));
  assert.match(payload.textContent, /No completed time log/);
  assert.match(payload.textContent, /\/time-logs/);
  assert.ok(payload.htmlContent.includes('Open Time Logs'));

  const log = queryOne(
    `SELECT * FROM notification_logs
     WHERE user_id = ? AND notification_type = 'unlogged_day' AND reference_date = ?`,
    [primary.userId, today]
  );
  assert.equal(log.status, 'sent');
  assert.equal(log.provider_message_id, 'mock-message-1');
  assert.ok(log.sent_at);
});

test('duplicate unlogged-day reminder is not sent twice', async () => {
  const beforeCount = brevoRequests.length;
  const result = await runUnloggedDayReminders({ today });

  assert.equal(result.sent, 0);
  assert.equal(brevoRequests.length, beforeCount);
});

test('a completed log for the day suppresses the reminder', async () => {
  await completeLog(primary.token, today);

  const result = await runUnloggedDayReminders({ today });
  assert.equal(result.sent, 0);
  const outcome = result.results.find((entry) => entry.user_id === primary.userId);
  assert.equal(outcome.reason, 'already_logged');
});

test('provider failures are recorded without throwing', async () => {
  failedStudent = await registerStudent('reminder.failed@test.edu.ph');
  await configureProfile(failedStudent.token, {
    start_date: addDays(today, -30),
    working_days: getDayName(today)
  });

  brevoMode = 'fail';
  try {
    const result = await runUnloggedDayReminders({ today });
    assert.equal(result.failed, 1);
  } finally {
    brevoMode = 'ok';
  }

  const log = queryOne(
    `SELECT * FROM notification_logs
     WHERE user_id = ? AND notification_type = 'unlogged_day' AND reference_date = ?`,
    [failedStudent.userId, today]
  );
  assert.equal(log.status, 'failed');
  assert.ok(log.error_message);
});

test('missing Brevo configuration is a controlled error', async () => {
  const savedKey = process.env.BREVO_API_KEY;
  process.env.BREVO_API_KEY = '';

  try {
    const result = await sendEmail({
      to: 'someone@test.example',
      subject: 'Test',
      textContent: 'Test',
      htmlContent: '<p>Test</p>'
    });
    assert.equal(result.ok, false);
    assert.equal(result.statusCode, 503);
  } finally {
    process.env.BREVO_API_KEY = savedKey;
  }
});

test('manual reminder trigger requires authentication', async () => {
  const res = await request(app).post('/api/reminders/run');
  assert.equal(res.status, 401);
});

test('manual reminder trigger only considers the authenticated student', async () => {
  const profileless = await registerStudent('reminder.profileless@test.edu.ph');
  const beforeCount = brevoRequests.length;

  const res = await request(app)
    .post('/api/reminders/run')
    .set('Authorization', `Bearer ${primary.token}`);

  assert.equal(res.status, 200);
  assert.equal(res.body.data.enabled, true);
  assert.equal(typeof res.body.data.unlogged, 'object');
  assert.equal(typeof res.body.data.weekly, 'object');
  assert.equal(res.body.data.unlogged.candidates, 1);
  assert.equal(res.body.data.weekly.candidates, 1);

  const newRequests = brevoRequests.slice(beforeCount);
  assert.equal(
    newRequests.some((entry) => entry.body?.to?.[0]?.email === profileless.email),
    false
  );
});

test('disabled reminders do not send anything', async () => {
  const beforeCount = brevoRequests.length;
  process.env.ENABLE_REMINDERS = 'false';

  try {
    const res = await request(app)
      .post('/api/reminders/run')
      .set('Authorization', `Bearer ${primary.token}`);

    assert.equal(res.status, 200);
    assert.equal(res.body.data.enabled, false);
    assert.equal(res.body.data.reason, 'disabled');
    assert.equal(brevoRequests.length, beforeCount);
  } finally {
    process.env.ENABLE_REMINDERS = 'true';
  }
});

test('pending weekly report reminder is sent once and stops after saving', async () => {
  weeklyStudent = await registerStudent('reminder.weekly@test.edu.ph');
  await configureProfile(weeklyStudent.token, {
    start_date: addDays(lastWeekStart, -14),
    working_days: 'Monday,Tuesday,Wednesday,Thursday,Friday'
  });
  await completeLog(weeklyStudent.token, lastWeekFriday);

  const beforeCount = brevoRequests.length;
  const first = await runPendingWeeklyReportReminders({
    referenceDate: lastWeekFriday,
    force: true
  });

  assert.equal(first.sent, 1);
  const sent = brevoRequests
    .slice(beforeCount)
    .find((entry) => entry.body?.to?.[0]?.email === weeklyStudent.email);
  assert.ok(sent);
  assert.match(sent.body.subject, new RegExp(`${lastWeekStart} to ${addDays(lastWeekStart, 6)}`));
  assert.match(sent.body.textContent, /\/reports/);

  const second = await runPendingWeeklyReportReminders({
    referenceDate: lastWeekFriday,
    force: true
  });
  assert.equal(second.sent, 0);

  const saved = await request(app)
    .post('/api/reports/weekly')
    .set('Authorization', `Bearer ${weeklyStudent.token}`)
    .send({ week_start: lastWeekStart, summary: 'Saved before the reminder check.' });
  assert.equal(saved.status, 201);

  const third = await runPendingWeeklyReportReminders({
    referenceDate: lastWeekFriday,
    force: true
  });
  assert.equal(third.sent, 0);
  const outcome = third.results.find((entry) => entry.user_id === weeklyStudent.userId);
  assert.equal(outcome.reason, 'report_saved');
});

test('weeks without any entries do not trigger a weekly reminder', async () => {
  emptyStudent = await registerStudent('reminder.empty@test.edu.ph');
  await configureProfile(emptyStudent.token, {
    start_date: addDays(lastWeekStart, -14),
    working_days: 'Monday,Tuesday,Wednesday,Thursday,Friday'
  });

  const result = await runPendingWeeklyReportReminders({
    referenceDate: lastWeekFriday,
    userId: emptyStudent.userId,
    force: true
  });

  assert.equal(result.candidates, 1);
  assert.equal(result.sent, 0);
  assert.equal(result.results[0].reason, 'no_week_entries');
});
