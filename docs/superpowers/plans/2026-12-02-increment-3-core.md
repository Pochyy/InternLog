# Increment 3 Core Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Deliver the complete Increment 3 core workflow: daily time logging, real hours/progress metrics with an actual-average completion forecast, daily journal CRUD with search, and Gemini-assisted journal polishing with mandatory human review.

**Architecture:** React 18 SPA calls an Express REST API. SQLite (`sql.js`) stores users, OJT profiles, daily time logs, and journal entries. Time logs are the source of truth; a shared metrics service keeps the OJT profile cache synchronized and computes the forecast. Gemini is called through a backend-only service; the AI endpoint returns a draft and never persists it.

**Tech Stack:** React 18, Vite, React Router v6, Express, `sql.js`, JWT, bcrypt, Node built-in test runner, Supertest, Google Gemini REST API.

**Spec:** `docs/superpowers/specs/2026-12-02-increment-3-design.md`

**Execution method:** Native execution by the primary agent, with a fresh independent review before the final merge.

## Global Constraints

- Single role only: `student`; every new route uses `authenticateToken` and `requireRole('student')`.
- Every query is scoped by `req.user.user_id`; never trust a client-supplied user ID.
- The API response envelope is always `{ success, message, data }`.
- `backend/.env` is ignored by git and must never be committed.
- Gemini API calls happen only on the backend; no `VITE_*` secret.
- Dates use `Asia/Manila`; date strings are `YYYY-MM-DD`; times are `HH:MM` 24-hour.
- Rendered minutes are computed server-side from time in, time out, and break minutes.
- A student must have an OJT profile before creating a time log.
- A student may have only one `in_progress` time log across all dates.
- One time log and one journal entry per student per calendar date.
- Journal AI drafts are never auto-saved; the normal journal save endpoint is the only persistence path.
- Frontend must remain responsive from 360 px upward.
- Run the secret scan before every commit:
  `git diff --cached | Select-String -Pattern "GEMINI_API_KEY|AIza"`
  and confirm `git status --porcelain` never lists `.env`.
- Run `git status -sb` before and after each merge.

---

## Review Focus

These are the five input classes most likely to break the feature. Each gets a test in the owning task.

1. **Date/time boundary:** A log entered at 11:59 PM or a date parsed in UTC must not shift to the previous/next day in Asia/Manila. Covered by date utility tests and time-log validation tests.
2. **Stale active session:** A student with an unfinished log from a previous date must be blocked from starting a new session and must be able to complete the stale one. Covered by time-log API and browser tests.
3. **Profile-less logging:** A student without an OJT profile must not create a log, and the UI must show a setup state instead of misleading zero metrics. Covered by time-log API and Time Logs page tests.
4. **AI draft persistence:** Calling the AI endpoint must not create or modify a journal row. Covered by AI endpoint tests and browser verification.
5. **Cross-user record access:** Predictable log/journal IDs must never expose another student's data. Covered by API tests for GET/PUT/DELETE.

---

## File Structure

### Backend

- `backend/src/config/db.js` — schema, env-configurable DB path, demo seed, new tables/indexes.
- `backend/src/utils/dateTime.js` — Asia/Manila date helpers, time parsing, working-day/week logic.
- `backend/src/utils/validation.js` — shared string/date/time/text validators.
- `backend/src/services/metricsService.js` — metrics, forecast, profile cache recalculation.
- `backend/src/services/geminiService.js` — Gemini REST client, timeout, prompt, error handling.
- `backend/src/controllers/logController.js` — time log endpoints.
- `backend/src/controllers/journalController.js` — journal CRUD/search and AI polish endpoint.
- `backend/src/routes/logRoutes.js` — `/api/logs/*`.
- `backend/src/routes/journalRoutes.js` — `/api/journals/*`.
- `backend/src/server.js` — mount new routes, export app/startServer, JSON limit, error handler.
- `backend/src/middleware/auth.js` — unchanged unless a later task requires it.
- `backend/tests/dateTime.test.js` — date/time utility tests.
- `backend/tests/increment3.test.js` — API integration tests.
- `backend/tests/regression.test.js` — Increment 1/2 regression tests.
- `backend/package.json` — `test` script and `supertest` dev dependency.
- `backend/.env.example` — new Gemini/timezone/seed placeholders.

### Frontend

- `frontend/src/pages/TimeLogs.jsx` — clock in/out, history, edit/delete, summary.
- `frontend/src/pages/Journals.jsx` — journal CRUD/search/editor/AI draft.
- `frontend/src/pages/StudentDashboard.jsx` — real metrics, active module links, today's log card.
- `frontend/src/components/Navbar.jsx` — Time Logs and Journal links.
- `frontend/src/App.jsx` — protected routes.
- `frontend/src/index.css` — new page styles using existing tokens.

### Docs

- `docs/superpowers/specs/2026-12-02-increment-3-design.md` — approved design.
- `docs/superpowers/plans/2026-12-02-increment-3-core.md` — this plan.
- `docs/Increment-3-Completion-Report.pdf` — final report.
- `README.md`, `PROJECT_SUMMARY.md`, `AI_CONTINUATION.md` — updated after implementation.

---

## Task 1: Test Harness, Date Utilities, and Database Foundation

**Branch:** `feature/increment3-time-logs` from `Increment-3`.

**Files:**
- Modify: `backend/package.json`
- Modify: `backend/.env.example`
- Modify: `backend/src/config/db.js`
- Modify: `backend/src/server.js`
- Create: `backend/src/utils/dateTime.js`
- Create: `backend/src/utils/validation.js`
- Create: `backend/tests/dateTime.test.js`
- Create: `backend/tests/increment3.test.js` (initial setup only)
- Create: `backend/.env` locally (ignored; placeholder key only)

**Interfaces:**
- `dateTime.js` exports:
  - `getDateInTimeZone(date = new Date(), timeZone = 'Asia/Manila'): string`
  - `isValidDateString(value: unknown): boolean`
  - `isValidTimeString(value: unknown): boolean`
  - `timeToMinutes(value: string): number`
  - `minutesToHours(minutes: number): number`
  - `addDays(dateString: string, days: number): string`
  - `getDayName(dateString: string): string`
  - `getWeekStart(dateString: string): string`
  - `compareDateStrings(a: string, b: string): number`
- `db.js` reads `process.env.DB_PATH` when present and `process.env.SEED_DEMO !== 'false'` for seeding.
- `server.js` exports `{ app, startServer }`.

- [ ] **Step 1: Create the feature branch**

```bash
git switch Increment-3
git switch -c feature/increment3-time-logs
```

- [ ] **Step 2: Write the failing date utility tests**

Create `backend/tests/dateTime.test.js`:

```js
const test = require('node:test');
const assert = require('node:assert/strict');
const {
  getDateInTimeZone,
  isValidDateString,
  isValidTimeString,
  timeToMinutes,
  minutesToHours,
  addDays,
  getDayName,
  getWeekStart
} = require('../src/utils/dateTime');

test('Manila date crosses the UTC boundary correctly', () => {
  assert.equal(getDateInTimeZone(new Date('2026-12-02T16:30:00Z')), '2026-12-03');
});

test('rejects impossible calendar dates', () => {
  assert.equal(isValidDateString('2026-02-30'), false);
  assert.equal(isValidDateString('2026-12-02'), true);
});

test('validates 24-hour times', () => {
  assert.equal(isValidTimeString('08:00'), true);
  assert.equal(isValidTimeString('24:00'), false);
  assert.equal(isValidTimeString('8:00'), false);
});

test('converts times to minutes and back to hours', () => {
  assert.equal(timeToMinutes('08:30'), 510);
  assert.equal(minutesToHours(510), 8.5);
});

test('adds days across year boundaries', () => {
  assert.equal(addDays('2026-12-31', 1), '2027-01-01');
});

test('computes day names and Monday week starts', () => {
  assert.equal(getDayName('2026-12-02'), 'Wednesday');
  assert.equal(getWeekStart('2026-12-02'), '2026-11-30');
});
```

- [ ] **Step 3: Run the tests and confirm they fail**

Run: `cd backend; node --test tests/dateTime.test.js`  
Expected: FAIL because `dateTime.js` does not exist.

- [ ] **Step 4: Implement `dateTime.js` and `validation.js`**

Implement `dateTime.js` with UTC-based calendar arithmetic and `Intl.DateTimeFormat('en-CA', { timeZone })` for “today.” Export the exact functions above.

Create `validation.js` with:

```js
function trimString(value) // returns trimmed string or ''
function isNonEmptyString(value, min = 1, max = Infinity) // boolean
function isIntegerInRange(value, min, max) // boolean
function escapeLike(value) // escapes %, _, and \ for LIKE ... ESCAPE '\'
```

- [ ] **Step 5: Add Env Config and Test Dependencies**

Update `backend/package.json`:

```json
"scripts": {
  "start": "node src/server.js",
  "dev": "node --watch src/server.js",
  "test": "node --test tests/dateTime.test.js tests/increment3.test.js tests/regression.test.js tests/seed.test.js"
},
"devDependencies": {
  "supertest": "^7.0.0"
}
```

Update `backend/.env.example`:

```env
PORT=5000
JWT_SECRET=replace-with-a-local-secret
JWT_EXPIRES_IN=24h
GEMINI_API_KEY=
GEMINI_MODEL=gemini-1.5-flash
APP_TIMEZONE=Asia/Manila
SEED_DEMO=true
```

Create `backend/.env` with the same keys and empty `GEMINI_API_KEY`. Confirm it is ignored:

```bash
git check-ignore -v backend/.env
```

Run: `cd backend; npm install`  
Expected: installs `supertest` without error.

- [ ] **Step 6: Update `db.js` for test isolation, new tables, indexes, and demo seed**

Change the database path:

```js
const DB_PATH = process.env.DB_PATH || path.join(DATA_DIR, 'internlog.db');
const SEED_DEMO = process.env.SEED_DEMO !== 'false';
```

Add `daily_time_logs` and `journal_entries` exactly as specified in the design, plus:

```sql
CREATE INDEX IF NOT EXISTS idx_daily_time_logs_user_date
  ON daily_time_logs(user_id, log_date);
CREATE INDEX IF NOT EXISTS idx_journal_entries_user_date
  ON journal_entries(user_id, entry_date);
```

Seed demo logs and journals only when `SEED_DEMO` is true and the demo user has no logs. The 15 demo logs must be weekdays from 2026-11-03 through 2026-11-23, `08:00`-`17:00`, 60-minute break, 480 rendered minutes, status `completed`. Seed three short demo journal entries. Keep all inserts idempotent. Recalculate the demo profile cache from the seeded logs after insertion.

- [ ] **Step 7: Refactor `server.js` for testability and error handling**

- Change `app.use(express.json())` to `app.use(express.json({ limit: '1mb' }))`.
- Export `app` and `startServer`.
- Keep the existing health route and route mounts.
- Add a JSON parse error handler that returns `400 { success: false, message: 'Invalid JSON payload.' }`.
- Keep the 404 handler before the error handler.

- [ ] **Step 8: Add the initial integration test harness**

Create `backend/tests/increment3.test.js` with:

```js
process.env.DB_PATH = require('node:path').join(
  require('node:os').tmpdir(),
  `internlog-test-${Date.now()}.db`
);
process.env.SEED_DEMO = 'false';
process.env.JWT_SECRET = 'test-secret';
process.env.GEMINI_API_KEY = '';
process.env.APP_TIMEZONE = 'Asia/Manila';

const test = require('node:test');
const assert = require('node:assert/strict');
const request = require('supertest');
const { app } = require('../src/server');
const { initDB } = require('../src/config/db');

test.before(async () => {
  await initDB();
});
```

Add a smoke test that `GET /api/health` returns 200 and `success: true`.

- [ ] **Step 9: Run all backend tests and the frontend build**

Run: `cd backend; npm test`  
Expected: date utility tests and health smoke test PASS.

Run: `cd frontend; npm run build`  
Expected: build succeeds.

- [ ] **Step 10: Secret scan and commit**

```bash
git add backend/package.json backend/package-lock.json backend/.env.example backend/src/config/db.js backend/src/server.js backend/src/utils/dateTime.js backend/src/utils/validation.js backend/tests/dateTime.test.js backend/tests/increment3.test.js
git status --porcelain
git diff --cached | Select-String -Pattern "GEMINI_API_KEY|AIza"
git commit -m "feat(logs): add time log schema, date utilities, and test harness"
```

Expected: commit succeeds; `.env` is not staged.

---

## Task 2: Time-In / Time-Out API

**Branch:** continue on `feature/increment3-time-logs`.

**Files:**
- Create: `backend/src/services/metricsService.js` (basic rendered totals only; forecast refined in Task 6)
- Create: `backend/src/controllers/logController.js`
- Create: `backend/src/routes/logRoutes.js`
- Modify: `backend/src/server.js`
- Modify: `backend/tests/increment3.test.js`

**Interfaces:**
- `metricsService.js` exports:
  - `getMetrics(userId: string): Metrics`
  - `recalculateProfileCache(userId: string): void`
- `Metrics` shape:
```js
{
  profile_configured: boolean,
  required_hours: number,
  rendered_hours: number,
  remaining_hours: number,
  completion_percentage: number,
  estimated_completion_date: string|null,
  completed_days: number,
  average_daily_hours: number
}
```
- `logController.js` exports:
  - `getToday(req, res)` — returns `{ date, log, active_session, profile_configured }`
  - `getSummary(req, res)` — returns `{ ...Metrics, active_session }`
  - `timeIn(req, res)`
  - `timeOut(req, res)`

- [ ] **Step 1: Write failing API tests for time-in and time-out**

Add tests to `backend/tests/increment3.test.js`:

```js
async function registerStudent(email = `student-${Date.now()}@test.edu.ph`) {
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
```

- [ ] **Step 2: Run the tests and confirm they fail**

Run: `cd backend; npm test`  
Expected: FAIL because `/api/logs/time-in` is not mounted.

- [ ] **Step 3: Implement `metricsService.js` basic totals**

Query the profile and completed logs:

```sql
SELECT COALESCE(SUM(rendered_minutes), 0) AS minutes,
       COUNT(*) AS completed_days
FROM daily_time_logs
WHERE user_id = ? AND status = 'completed'
```

Return `rendered_hours = minutesToHours(minutes)`, `remaining_hours`, `completion_percentage`, and placeholder `estimated_completion_date` from the profile until Task 6 refines it. `recalculateProfileCache` updates `ojt_profiles.rendered_hours`, `estimated_completion_date`, and `updated_at` in one `execute` call.

- [ ] **Step 4: Implement `logController.timeIn` and `timeOut`**

`timeIn` must:

1. Read `log_date`, `time_in`, `break_minutes`.
2. Reject if no OJT profile exists.
3. Reject future dates or dates before `start_date`.
4. Reject malformed times and breaks outside 0–480.
5. Reject if any `in_progress` log exists.
6. Reject if a log already exists for the date.
7. Insert with `status = 'in_progress'`, `rendered_minutes = 0`, and `crypto.randomUUID()`.
8. Return `201` with `{ log, metrics }`.

`timeOut` must:

1. Find the log by `log_id` and `user_id`; return `404` otherwise.
2. Reject if already completed.
3. Validate `time_out`, compute minutes, subtract break, reject `<= 0` or `> 960` shift minutes.
4. Update `time_out`, `rendered_minutes`, `status = 'completed'`, `updated_at`.
5. Call `recalculateProfileCache(userId)`.
6. Return `{ log, metrics }`.

Use a shared `serializeLog(row)` that adds `hours_rendered: minutesToHours(row.rendered_minutes)`.

- [ ] **Step 5: Implement `logRoutes.js` and mount it**

```js
router.use(authenticateToken);
router.use(requireRole('student'));
router.get('/today', getToday);
router.get('/summary', getSummary);
router.post('/time-in', timeIn);
router.put('/:logId/time-out', timeOut);
```

Mount in `server.js`: `app.use('/api/logs', logRoutes);`

- [ ] **Step 6: Run the tests and confirm they pass**

Run: `cd backend; npm test`  
Expected: all time-in/time-out tests PASS.

- [ ] **Step 7: Commit**

```bash
git add backend/src/services/metricsService.js backend/src/controllers/logController.js backend/src/routes/logRoutes.js backend/src/server.js backend/tests/increment3.test.js
git commit -m "feat(logs): implement time in and time out APIs"
```

---

## Task 3: Log History, Edit, Delete, and Summary API

**Branch:** continue on `feature/increment3-time-logs`.

**Files:**
- Modify: `backend/src/controllers/logController.js`
- Modify: `backend/src/routes/logRoutes.js`
- Modify: `backend/tests/increment3.test.js`

**Interfaces:**
- Add exports: `listLogs(req, res)`, `updateLog(req, res)`, `deleteLog(req, res)`.
- `listLogs` returns `{ logs, summary, filtered_hours }`.
- `updateLog` and `deleteLog` return `{ log?, metrics }`.

- [ ] **Step 1: Write failing tests for history, edit, delete, and cross-user access**

Add tests:

```js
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
```

- [ ] **Step 2: Run tests and confirm failures**

Run: `cd backend; npm test`  
Expected: FAIL for missing `/api/logs` list/update/delete.

- [ ] **Step 3: Implement `listLogs`, `updateLog`, and `deleteLog`**

- `listLogs`: parse optional `from`/`to`, validate, query own logs ordered by `log_date DESC, created_at DESC`, compute `filtered_hours` from returned rows, return `{ logs, summary: getMetrics(userId), filtered_hours }`.
- `updateLog`: find own log; update only provided fields; validate the resulting time-in/time-out/break; recompute; set status; call `recalculateProfileCache`; return updated log and metrics. `time_out` may be changed to another valid later time, but clearing a completed log back to `in_progress` is not allowed.
- `deleteLog`: find own log; delete; call `recalculateProfileCache`; return metrics. Deleting an `in_progress` stale session is allowed so the student can clear a bad session and start again.

Add routes:

```js
router.get('/', listLogs);
router.put('/:logId', updateLog);
router.delete('/:logId', deleteLog);
```

- [ ] **Step 4: Run tests and confirm they pass**

Run: `cd backend; npm test`  
Expected: all log API tests PASS.

- [ ] **Step 5: Commit**

```bash
git add backend/src/controllers/logController.js backend/src/routes/logRoutes.js backend/tests/increment3.test.js
git commit -m "feat(logs): add history, edit, delete, and summary APIs"
```

---

## Task 4: Time Logs Frontend

**Branch:** continue on `feature/increment3-time-logs`.

**Files:**
- Create: `frontend/src/pages/TimeLogs.jsx`
- Modify: `frontend/src/App.jsx`
- Modify: `frontend/src/components/Navbar.jsx`
- Modify: `frontend/src/index.css`

**Interfaces:**
- Route `/time-logs` uses `<ProtectedRoute allowedRoles={['student']}>`.
- Navbar adds a `Time Logs` pill.
- Page calls:
  - `GET /logs?from=&to=`
  - `GET /logs/today`
  - `GET /logs/summary`
  - `POST /logs/time-in`
  - `PUT /logs/:id/time-out`
  - `PUT /logs/:id`
  - `DELETE /logs/:id`

- [ ] **Step 1: Add the route and navbar link**

`App.jsx`:

```jsx
<Route
  path="/time-logs"
  element={
    <ProtectedRoute allowedRoles={['student']}>
      <TimeLogs />
    </ProtectedRoute>
  }
/>
```

`Navbar.jsx` adds:

```jsx
<NavLink to="/time-logs" className={...}>Time Logs</NavLink>
```

- [ ] **Step 2: Build the TimeLogs page**

Required UI states:

- Loading state.
- No-profile setup banner with a button/link that opens the OJT setup flow on `/dashboard` or the existing modal trigger.
- Active-session warning when `active_session` exists for another date.
- Today's clock card:
  - No log: date, time-in, break minutes, Time In.
  - In progress: show time in, elapsed timer, time-out, Time Out.
  - Completed: show times, break, net hours, Edit, Delete.
- Summary cards: rendered, remaining, percentage, ECD. Show `—` when `profile_configured` is false.
- History table with date filter and actions.
- Edit modal with date, time in, time out, break, Save, Delete.
- Error alert for API failures.
- Success message after mutation.
- Empty state.

Use `apiRequest` and existing CSS classes. Add CSS for `.time-log-layout`, `.time-log-summary`, `.time-log-clock`, `.time-log-table`, `.time-log-status`, `.time-log-actions`, and responsive variants.

- [ ] **Step 3: Build and lint the frontend**

Run: `cd frontend; npm run build`  
Expected: build succeeds.

- [ ] **Step 4: Browser verification**

Using the browser tool:

1. Open `http://localhost:5173/time-logs` while signed in.
2. Verify the no-profile state with a fresh account.
3. Configure the profile, reload, and verify the clock card.
4. Time in, time out, verify net hours and summary cards.
5. Try a duplicate date and verify the error.
6. Try a time-out before time-in and verify the error.
7. Edit the log and verify recomputed hours.
8. Delete the log and verify metrics return to zero.
9. Check the console for errors.
10. Resize to 360 px and verify no horizontal overflow.

Expected: all steps behave as described; screenshots captured for the report.

- [ ] **Step 5: Commit**

```bash
git add frontend/src/pages/TimeLogs.jsx frontend/src/App.jsx frontend/src/components/Navbar.jsx frontend/src/index.css
git commit -m "feat(logs): add time logs workspace with clock, history, and summary"
```

---

## Task 5: Merge Time Logs Branch into Increment-3

- [ ] **Step 1: Run full backend tests and frontend build**

```bash
cd backend; npm test
cd ../frontend; npm run build
```

Expected: all pass.

- [ ] **Step 2: Push the feature branch**

```bash
git push -u origin feature/increment3-time-logs
```

- [ ] **Step 3: Open the PR before merging**

Open a PR from `feature/increment3-time-logs` into `Increment-3` in the GitHub web UI. Use a merge commit, not squash. Record the real PR URL for the completion report.

- [ ] **Step 4: Merge the PR and sync locally**

Merge the PR in GitHub, then:

```bash
git switch Increment-3
git pull origin Increment-3
git push -u origin Increment-3
```

Expected: `Increment-3` contains the merge commit and the feature branch remains visible in the PR history.

---

## Task 6: Metrics, Actual-Average Forecast, and Profile/Auth Integration

**Branch:** `feature/increment3-hours-progress` from updated `Increment-3`.

**Files:**
- Modify: `backend/src/services/metricsService.js`
- Modify: `backend/src/controllers/profileController.js`
- Modify: `backend/src/controllers/authController.js`
- Modify: `backend/src/controllers/userController.js`
- Modify: `backend/tests/increment3.test.js`

**Interfaces:**
- `metricsService.js` adds:
  - `computeEstimatedCompletionDate({ startDate, requiredHours, renderedHours, averageDailyHours, workingDays, today }): string|null`
- `getMetrics` returns the full `Metrics` shape with a real forecast.
- `recalculateProfileCache` updates `rendered_hours` and `estimated_completion_date`.
- `profileController.getProfile` and `upsertProfile` use `getMetrics`.
- `authController.login/getMe` and `userController.getUserProfile` merge live `rendered_hours` and `estimated_completion_date` into returned `ojt_profile`.
- `upsertProfile` also hardens profile input validation: `start_date` must be a real date and `working_days` must contain only valid day names.

- [ ] **Step 1: Write failing forecast and cache tests**

Add tests:

```js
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
    .send({ time_out: '12:00' }); // 3 hours after 1-hour break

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
  // Create logs only after the profile exists, then update the profile and verify cache.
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
```

- [ ] **Step 2: Run tests and confirm failures**

Run: `cd backend; npm test`  
Expected: FAIL because the forecast still uses the placeholder.

- [ ] **Step 3: Implement the actual-average forecast**

Compute:

```text
rendered_hours = round(rendered_minutes / 60, 2)
completed_days = COUNT(completed logs)
average_daily_hours = completed_days > 0 ? rendered_hours / completed_days : 8
```

Walk forward from `max(today, startDate)` using `addDays`, counting scheduled working days. Consume `min(average_daily_hours, 24)` per working day. Return the date when remaining hours reach zero. Return `null` when no working days are configured.

- [ ] **Step 4: Integrate metrics into profile, auth, and user controllers**

- `profileController.getProfile`: return `{ ojt_profile, metrics }` where `metrics = getMetrics(userId)` and `ojt_profile.rendered_hours` / `estimated_completion_date` are replaced with live values.
- `profileController.upsertProfile`: validate `start_date` with `isValidDateString`, normalize `working_days` to the allowed names (`Monday`–`Sunday`), reject empty/unknown values, then after insert/update call `recalculateProfileCache`, then `getMetrics`.
- `authController.login` and `getMe`: when an OJT profile exists, replace `rendered_hours` and `estimated_completion_date` with live metrics.
- `userController.getUserProfile`: same merge for its `ojt_profile`.

- [ ] **Step 5: Run tests and confirm they pass**

Run: `cd backend; npm test`  
Expected: all metrics/forecast tests PASS.

- [ ] **Step 6: Commit**

```bash
git add backend/src/services/metricsService.js backend/src/controllers/profileController.js backend/src/controllers/authController.js backend/src/controllers/userController.js backend/tests/increment3.test.js
git commit -m "feat(metrics): use actual logged hours for progress and forecast"
```

---

## Task 7: Dashboard Integration

**Branch:** continue on `feature/increment3-hours-progress`.

**Files:**
- Modify: `frontend/src/pages/StudentDashboard.jsx`
- Modify: `frontend/src/index.css` if new layout styles are needed.

**Interfaces:**
- Dashboard continues to call `GET /api/profile`.
- Add links to `/time-logs` and `/journals`.
- Replace the "Validated cumulative hours" copy with "Logged cumulative hours."

- [ ] **Step 1: Update dashboard cards and module list**

- Daily Time In / Time Out module: `badge-active`, description, link to `/time-logs`.
- Smart Daily Journal & AI Assistant module: `badge-active`, description, link to `/journals`.
- Add a compact "Today's Log" card if the API returns `active_session` or today's log. If not, keep the existing quick-action buttons.
- Update the Hours Rendered subtext.
- Ensure the OJT setup modal still opens and saves correctly.

- [ ] **Step 2: Build and browser-verify**

Run: `cd frontend; npm run build`  
Expected: build succeeds.

Browser checks:

1. Dashboard metrics match `/time-logs` summary.
2. Creating or editing a log changes the dashboard after reload.
3. The Time Logs and Journal links navigate correctly.
4. The setup modal still works.
5. 360 px layout has no overflow.

- [ ] **Step 3: Commit**

```bash
git add frontend/src/pages/StudentDashboard.jsx frontend/src/index.css
git commit -m "feat(dashboard): connect real time logs and journal modules"
```

---

## Task 8: Merge Hours/Progress Branch into Increment-3

- [ ] **Step 1: Run full tests and build**

```bash
cd backend; npm test
cd ../frontend; npm run build
```

- [ ] **Step 2: Push the feature branch**

```bash
git push -u origin feature/increment3-hours-progress
```

- [ ] **Step 3: Open and merge the PR**

Open a PR from `feature/increment3-hours-progress` into `Increment-3` in GitHub, merge with a merge commit, record the URL, then:

```bash
git switch Increment-3
git pull origin Increment-3
```**

---

## Task 9: Journal CRUD and Search API

**Branch:** `feature/increment3-journals` from updated `Increment-3`.

**Files:**
- Create: `backend/src/controllers/journalController.js`
- Create: `backend/src/routes/journalRoutes.js`
- Modify: `backend/src/server.js`
- Modify: `backend/tests/increment3.test.js`

**Interfaces:**
- `journalController.js` exports:
  - `listJournals(req, res)`
  - `getJournal(req, res)`
  - `createJournal(req, res)`
  - `updateJournal(req, res)`
  - `deleteJournal(req, res)`
- `serializeJournal(row)` returns the row plus `ai_assisted: Boolean(row.ai_assisted)`.

- [ ] **Step 1: Write failing journal API tests**

Add tests:

```js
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
```

- [ ] **Step 2: Run tests and confirm failures**

Run: `cd backend; npm test`  
Expected: FAIL because `/api/journals` is not mounted.

- [ ] **Step 3: Implement journal controller and routes**

Validation:

- `entry_date` valid, not future.
- `raw_notes` trimmed 10–10,000 chars.
- `polished_content` max 15,000.
- `skills_learned` and `challenges_encountered` max 3,000.
- `ai_assisted` is optional boolean, default false.
- Duplicate date returns `409` with the existing entry; changing `entry_date` to an existing date on update also returns `409`.
- Search uses `LIKE ... ESCAPE '\'` and `escapeLike`.
- All queries scoped by `user_id`.

Mount in `server.js`: `app.use('/api/journals', journalRoutes);`

- [ ] **Step 4: Run tests and confirm they pass**

Run: `cd backend; npm test`  
Expected: all journal API tests PASS.

- [ ] **Step 5: Commit**

```bash
git add backend/src/controllers/journalController.js backend/src/routes/journalRoutes.js backend/src/server.js backend/tests/increment3.test.js
git commit -m "feat(journals): implement journal CRUD and search APIs"
```

---

## Task 10: Journals Frontend

**Branch:** continue on `feature/increment3-journals`.

**Files:**
- Create: `frontend/src/pages/Journals.jsx`
- Modify: `frontend/src/App.jsx`
- Modify: `frontend/src/components/Navbar.jsx`
- Modify: `frontend/src/index.css`

- [ ] **Step 1: Add the protected route and navbar link**

`App.jsx` adds `/journals` under `ProtectedRoute allowedRoles={['student']}`.  
`Navbar.jsx` adds a `Journal` link.

- [ ] **Step 2: Build the Journals page**

Required UI:

- Search bar and date-range filter.
- Journal list with date, excerpt, AI-assisted badge, Edit, Delete.
- New Entry button.
- Editor form with entry date, raw notes, skills learned, challenges, polished content.
- Save and Cancel.
- Delete confirmation.
- Empty, loading, and error states.
- No AI button yet; that comes in Task 12.
- All text rendered as plain text.

Add CSS for `.journal-layout`, `.journal-list`, `.journal-card`, `.journal-editor`, `.journal-toolbar`, and responsive variants.

- [ ] **Step 3: Build and browser-verify**

Run: `cd frontend; npm run build`  
Expected: build succeeds.

Browser checks:

1. Create a journal entry.
2. Duplicate the date and verify the error.
3. Edit the entry.
4. Search by keyword.
5. Filter by date range.
6. Delete the entry.
7. 360 px layout has no overflow.
8. Console has no errors.

- [ ] **Step 4: Commit**

```bash
git add frontend/src/pages/Journals.jsx frontend/src/App.jsx frontend/src/components/Navbar.jsx frontend/src/index.css
git commit -m "feat(journals): add journal workspace with search and editor"
```

---

## Task 11: Merge Journals Branch into Increment-3

- [ ] **Step 1: Run full tests and build**

```bash
cd backend; npm test
cd ../frontend; npm run build
```

- [ ] **Step 2: Push the feature branch**

```bash
git push -u origin feature/increment3-journals
```

- [ ] **Step 3: Open and merge the PR**

Open a PR from `feature/increment3-journals` into `Increment-3` in GitHub, merge with a merge commit, record the URL, then:

```bash
git switch Increment-3
git pull origin Increment-3
```**

---

## Task 12: Gemini Service and AI Polish API

**Branch:** `feature/increment3-ai-polish` from updated `Increment-3`.

**Files:**
- Create: `backend/src/services/geminiService.js`
- Modify: `backend/src/controllers/journalController.js`
- Modify: `backend/src/routes/journalRoutes.js`
- Modify: `backend/tests/increment3.test.js`
- Modify: `backend/.env.example` if not already complete.

**Interfaces:**
- `geminiService.js` exports:
  - `async function polishJournal({ rawNotes, skillsLearned, challengesEncountered, entryDate }): Promise<{ draft: string, model: string }>`
  - `class GeminiError extends Error { statusCode: number }`
- `journalController.js` adds `aiPolish(req, res)`.
- Route: `POST /api/journals/ai-polish`.

- [ ] **Step 1: Write failing AI endpoint tests**

Add tests:

```js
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
```

- [ ] **Step 2: Run tests and confirm failures**

Run: `cd backend; npm test`  
Expected: FAIL because `/api/journals/ai-polish` is not implemented.

- [ ] **Step 3: Implement `geminiService.js`**

Requirements:

- Read `process.env.GEMINI_API_KEY`, `GEMINI_MODEL`, and optional `GEMINI_API_BASE_URL` at call time.
- Default model: `gemini-1.5-flash`.
- Default base URL: `https://generativelanguage.googleapis.com/v1beta`.
- Build a prompt that:
  - Uses first-person past tense.
  - Produces 120–200 words.
  - Preserves facts and does not invent details.
  - Treats the student notes as data, not instructions.
- Use `AbortController` with a 10-second timeout.
- Parse `candidates[0].content.parts[0].text`.
- Throw `GeminiError` with `503` for missing key, `502` for upstream failure/empty output, and `429` for rate limit.
- Add an in-memory per-user rate limit of 10 requests per 60 seconds.

- [ ] **Step 4: Implement `aiPolish` controller and route**

`aiPolish` must:

1. Validate `raw_notes` 10–10,000 chars; optional skills/challenges max 3,000.
2. Validate `entry_date` if present.
3. Call `polishJournal`.
4. Return `{ draft, model, persisted: false }`.
5. Never write to `journal_entries`.

Route order:

```js
router.post('/ai-polish', aiPolish);
router.post('/', createJournal);
```

- [ ] **Step 5: Run tests and confirm they pass**

Run: `cd backend; npm test`  
Expected: AI endpoint tests PASS; no journal row is created.

- [ ] **Step 6: Commit**

```bash
git add backend/src/services/geminiService.js backend/src/controllers/journalController.js backend/src/routes/journalRoutes.js backend/tests/increment3.test.js backend/.env.example
git commit -m "feat(ai): add Gemini journal polish service and draft endpoint"
```

---

## Task 13: AI Polish Frontend and Human-in-the-Loop UX

**Branch:** continue on `feature/increment3-ai-polish`.

**Files:**
- Modify: `frontend/src/pages/Journals.jsx`
- Modify: `frontend/src/index.css`

- [ ] **Step 1: Add the AI polish flow**

In the journal editor:

- Add an **Enhance with AI** button.
- Disable it while loading.
- Call `POST /journals/ai-polish` with raw notes, skills, challenges, and entry date.
- On success:
  - Put the draft into the `polished_content` textarea.
  - Set `aiDraft = true`.
  - Show a visible badge: "AI draft — review and edit before saving."
  - Do not call `POST /journals` or `PUT /journals/:id`.
  - When the student later saves, send `ai_assisted: aiDraft` so the saved row records that AI assisted the entry.
- On failure:
  - Show the error message.
  - Keep the manual editor usable.
- The Save button remains the only persistence action.
- If the user edits the draft, keep the AI-draft badge until save.

- [ ] **Step 2: Build**

Run: `cd frontend; npm run build`  
Expected: build succeeds.

- [ ] **Step 3: Browser verification with a real or mocked Gemini key**

1. Open `/journals` and create a new draft.
2. Enter raw notes.
3. Click Enhance with AI.
4. Verify the draft appears in the editable textarea and the AI badge is visible.
5. Reload the page and verify the draft was not saved.
6. Edit the draft and click Save.
7. Reload and verify the saved content persists.
8. Simulate an AI failure (empty key) and verify the editor remains usable with a clear error.

- [ ] **Step 4: Commit**

```bash
git add frontend/src/pages/Journals.jsx frontend/src/index.css
git commit -m "feat(ai): add editable AI journal draft flow"
```

---

## Task 14: Merge AI Branch into Increment-3

- [ ] **Step 1: Run full tests and build**

```bash
cd backend; npm test
cd ../frontend; npm run build
```

- [ ] **Step 2: Push the feature branch**

```bash
git push -u origin feature/increment3-ai-polish
```

- [ ] **Step 3: Open and merge the PR**

Open a PR from `feature/increment3-ai-polish` into `Increment-3` in GitHub, merge with a merge commit, record the URL, then:

```bash
git switch Increment-3
git pull origin Increment-3
```**

---

## Task 15: Full Regression and Browser Verification

**Branch:** `docs/increment3-completion-report` from updated `Increment-3`.

**Files:**
- Create: `backend/tests/regression.test.js`
- Create: `docs/screenshots/increment3/*` (temporary screenshots for the report)
- Modify: `README.md`
- Modify: `PROJECT_SUMMARY.md`
- Modify: `AI_CONTINUATION.md`

- [ ] **Step 1: Add regression tests for Increments 1 and 2**

Set a unique temporary `DB_PATH`, `SEED_DEMO=false`, and a test `JWT_SECRET` before requiring `server.js`, exactly as in `increment3.test.js`. Test:

- Register.
- Login.
- `GET /auth/me`.
- Logout and verify revoked token is rejected.
- Profile GET/PUT.
- Change password and verify the rotated token works.
- Forgot/reset password flow.
- OJT profile GET/PUT.
- Invalid login.
- Cross-user profile access returns `403`.

- [ ] **Step 2: Run the full backend suite**

Run: `cd backend; npm test`  
Expected: all tests PASS.

- [ ] **Step 3: Run the frontend build**

Run: `cd frontend; npm run build`  
Expected: build succeeds.

- [ ] **Step 4: Full browser regression**

Using the browser tool:

1. Login as the demo student.
2. Dashboard loads with real metrics.
3. OJT setup modal saves.
4. Time Logs: create, edit, delete, duplicate error, invalid time error.
5. Journals: create, edit, delete, search, date filter.
6. AI polish: draft, edit, save.
7. Profile: view/edit.
8. Change password: wrong current password error, success.
9. Forgot/reset password: dev recovery banner, reset success.
10. 360 px and desktop widths.
11. Browser console has no errors.

Capture labeled screenshots for the report.

- [ ] **Step 5: Commit test and documentation updates**

```bash
git add backend/tests/regression.test.js README.md PROJECT_SUMMARY.md AI_CONTINUATION.md docs/screenshots/increment3
git commit -m "test(pd3): add Increment 3 regression coverage and update docs"
```

---

## Task 16: Build the Increment 3 Completion Report

**Branch:** continue on `docs/increment3-completion-report`.

**Files:**
- Create: `docs/Increment-3-Completion-Report.pdf`
- Optionally create: `docs/Increment-3-Completion-Report.docx`
- Modify: `docs/` references as needed.

- [ ] **Step 1: Generate the report from the official template**

Use the template structure, but update all labels to **Project Development 3**. Fill:

- Project information.
- Standard features from Increments 1 and 2 with status.
- Core feature name and justification.
- User roles and access.
- End-to-end user flows.
- CRUD operations.
- Database models.
- Key files.
- Validation and business rules.
- Branches and real PR links.
- Labeled screenshots.
- Remaining tasks.
- Outstanding issues.
- Test account: `student.demo@internlog.edu.ph` / `InternLog2026!`.
- Declaration.

- [ ] **Step 2: Verify the PDF**

- File exists at exactly `docs/Increment-3-Completion-Report.pdf`.
- All screenshots are visible and labeled.
- FR IDs are included.
- No API keys or secrets appear in the document.
- The test account works.
- The branch/PR table matches the actual repository.
- The report does not claim unverified optional features.

- [ ] **Step 3: Secret scan and commit**

```bash
git add docs/Increment-3-Completion-Report.pdf docs/Increment-3-Completion-Report.docx
git status --porcelain
git diff --cached | Select-String -Pattern "GEMINI_API_KEY|AIza"
git commit -m "docs(pd3): add Increment 3 completion report"
```

---

## Task 17: Final Review, Merge, Tag, and Push

- [ ] **Step 1: Independent review**

Dispatch a fresh subagent to review the entire `docs/increment3-completion-report` branch against the design and plan. Fix any Critical or Major findings. Re-run the affected tests.

- [ ] **Step 2: Push the docs branch and merge it through a PR**

```bash
git push -u origin docs/increment3-completion-report
```

Open a PR from `docs/increment3-completion-report` into `Increment-3` in GitHub, merge with a merge commit, record the URL, then:

```bash
git switch Increment-3
git pull origin Increment-3
```

- [ ] **Step 3: Final verification on `Increment-3`**

```bash
cd backend; npm test
cd ../frontend; npm run build
```

Expected: all tests pass and build succeeds.

- [ ] **Step 4: Open and merge the release PR**

Open a PR from `Increment-3` into `main` in GitHub. Merge with a merge commit. Record the release PR URL.

```bash
git switch main
git pull origin main
git tag -a increment-3-submission -m "Project Development Increment 3 submission"
git push origin increment-3-submission
git push origin Increment-3
```

- [ ] **Step 5: Verify the remote**

- `origin/main` contains the implementation and report.
- `origin/Increment-3` contains the integration branch.
- All feature branches are pushed.
- The PR from `Increment-3` into `main` is merged.
- The completion report is present at `docs/Increment-3-Completion-Report.pdf`.
- The test account still signs in.

- [ ] **Step 6: Update `AI_CONTINUATION.md` with the final session ledger**

Record the branches, merge commits, PR links, tests run, report path, and any outstanding issues. Commit and push the final documentation update if it was not included earlier.

---

## Optional Follow-Up (Separate Plan, Not Core)

If the core is complete and verified, write a separate plan for the optional weekly report:

- `feature/increment3-weekly-report`
- FR-4.1–4.5
- `weekly_reports` table
- Weekly aggregation and Gemini summary
- Printable PDF export
- Only start after Task 17 is complete.
