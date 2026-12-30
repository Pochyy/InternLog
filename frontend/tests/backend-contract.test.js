import { test } from 'node:test';
import assert from 'node:assert/strict';
import { apiRequest, downloadFile } from '../src/api.js';

// Explicitly opt in only for a disposable, seeded H2 backend. Never point at other data.
const endpoint = process.env.INTERNLOG_ISOLATED_API;
const password = process.env.INTERNLOG_ISOLATED_DEMO_PASSWORD;

test('web API client against an isolated backend: attendance, journal, report, logout', {
  skip: !endpoint || !password
}, async () => {
  const base = new URL(endpoint);
  assert.equal(base.protocol, 'http:');
  assert.equal(base.hostname, '127.0.0.1');
  assert.ok(base.port && base.port !== '5000', 'Use a dedicated smoke-test port, not the normal API port');
  assert.equal(base.pathname, '/api');
  let token = null, redirected = false, pdf = null, downloaded = false;
  const fetchReal = globalThis.fetch;
  globalThis.localStorage = { getItem: () => token, removeItem: () => { token = null; } };
  globalThis.window = { location: { pathname: '/dashboard', assign: () => { redirected = true; } } };
  globalThis.document = {
    createElement: () => ({ click: () => { downloaded = true; }, remove: () => {} }),
    body: { appendChild: () => {} }
  };
  const createUrl = URL.createObjectURL;
  URL.createObjectURL = blob => { pdf = blob; return createUrl(blob); };
  globalThis.fetch = (url, options) => {
    // Leave the production client untouched; replace only the host in this test process.
    const original = new URL(url);
    assert.ok(original.pathname.startsWith('/api/'));
    return fetchReal(base.origin + original.pathname + original.search, options);
  };
  const json = (method, body) => ({ method, body: JSON.stringify(body) });
  try {
    const login = await apiRequest('/auth/login', json('POST', { email: 'student.demo@example.invalid', password }));
    assert.equal(login.data.user.email, 'student.demo@example.invalid');
    assert.equal(login.data.user.email_verified, true);
    token = login.data.token;
    const me = await apiRequest('/auth/me');
    assert.equal(me.data.user.user_id, login.data.user.user_id);
    const parts = Object.fromEntries(new Intl.DateTimeFormat('en-CA', {
      timeZone: 'Asia/Manila', year: 'numeric', month: '2-digit', day: '2-digit'
    }).formatToParts(new Date()).map(({ type, value }) => [type, value]));
    const date = parts.year + '-' + parts.month + '-' + parts.day;
    // A second run on the same disposable server validates the existing synthetic log
    // rather than attempting to create a duplicate as though the database were empty.
    const today = await apiRequest('/logs/today');
    let attendance = today.data.log;
    if (!attendance) {
      const started = await apiRequest('/logs/time-in', json('POST', { log_date: date, time_in: '08:00', break_minutes: 60 }));
      attendance = started.data.log;
    }
    if (attendance.status === 'in_progress') {
      attendance = (await apiRequest('/logs/' + attendance.log_id + '/time-out', json('PUT', { time_out: '17:00' }))).data.log;
    }
    assert.equal(attendance.rendered_minutes, 480);
    await assert.rejects(apiRequest('/logs/time-in', json('POST', { log_date: date, time_in: '08:00' })), e => e.status === 409);
    const prior = await apiRequest('/journals?from=' + date + '&to=' + date);
    const existing = prior.data.journals.find(entry => entry.entry_date === date);
    const payload = { entry_date: date, raw_notes: 'Synthetic web smoke notes' };
    const journal = existing
      ? await apiRequest('/journals/' + existing.journal_id, json('PUT', payload))
      : await apiRequest('/journals', json('POST', payload));
    assert.ok(journal.data.journal.journal_id);
    const monday = new Date(date + 'T00:00:00Z');
    monday.setUTCDate(monday.getUTCDate() - ((monday.getUTCDay() + 6) % 7));
    const week = monday.toISOString().slice(0, 10);
    const detail = await apiRequest('/reports/weekly?week_start=' + week);
    const summary = { summary: 'Synthetic smoke report', source_revision: detail.data.source_revision };
    const saved = detail.data.saved_report
      ? await apiRequest('/reports/weekly/' + detail.data.saved_report.report_id, json('PUT', summary))
      : await apiRequest('/reports/weekly', json('POST', { week_start: week, ...summary }));
    await downloadFile('/reports/weekly/' + saved.data.report.report_id + '/pdf', 'report.pdf');
    assert.equal(downloaded, true);
    assert.equal(await pdf.slice(0, 4).text(), '%PDF');
    await apiRequest('/auth/logout', { method: 'POST' });
    await assert.rejects(apiRequest('/logs'), e => e.status === 401);
    assert.equal(token, null);
    assert.equal(redirected, true);
  } finally {
    globalThis.fetch = fetchReal;
    URL.createObjectURL = createUrl;
  }
});
