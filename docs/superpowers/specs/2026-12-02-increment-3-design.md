# InternLog — Increment 3 Design Specification

**Date:** 2026-12-02  
**Project:** InternLog: A Smart OJT Journal and Hours Tracking System  
**Course:** IT342 — Systems Integration and Architecture 1  
**Increment:** Project Development Increment 3 — Daily Hours Tracking, Smart Journal, and AI Journal Polish  
**Status:** Approved design (based on the approved SRS, the Increment 2 Completion Report, and the project review discussion)

---

## 1. Intent and Why

InternLog's core purpose is to replace unreliable paper logbooks and fragmented notes with one student workspace that:

- records daily time in and time out,
- calculates rendered hours and internship progress automatically,
- keeps a daily work journal,
- helps students turn rough notes into formal journal entries with AI,
- and prepares the data needed for weekly academic reports.

Increment 1 delivered authentication, OJT placement setup, and dashboard forecasting. Increment 2 delivered profile management and credential recovery. Both are working and must remain operational.

Increment 3 must deliver the first complete, user-facing vertical slice of the system's actual daily workflow:

1. A student clocks in and out for a training day.
2. The system validates the entry, prevents duplicates, and computes net rendered hours.
3. The dashboard reflects the new totals and a more realistic completion forecast.
4. The student writes a daily journal entry linked to that date.
5. The student can request an AI-polished draft, review and edit it, and only then save it.

This increment is not about adding static screens. Every core operation must work end to end across React, Express, and SQLite.

---

## 2. Goals

### 2.1 Mandatory Core

| Goal | SRS requirements |
|---|---|
| Daily time in / time out for a selected date | FR-2.1 |
| Chronological validation and automatic net rendered hours | FR-2.2 |
| Duplicate-date prevention with edit support | FR-2.3 |
| Rendered hours, remaining hours, and completion percentage from real logs | FR-2.4 |
| Estimated completion date from remaining hours, actual daily average, and scheduled working days | FR-2.5 |
| Journal create, read, update, and delete linked to a training date | FR-3.1 |
| Raw notes for tasks, tools, and technical learnings | FR-3.2 |
| Gemini-powered "Enhance with AI" draft generation | FR-3.3 |
| Mandatory human-in-the-loop review before persistence | FR-3.4 |
| Journal search by date range and text keyword | FR-3.5 |

### 2.2 Optional / Stretch

Only after every mandatory core workflow is complete and verified:

| Goal | SRS requirements |
|---|---|
| Weekly aggregation of time logs and journals | FR-4.1, FR-4.2 |
| Gemini-generated weekly executive summary | FR-4.3 |
| Editable weekly summary before export | FR-4.4 |
| Printable PDF weekly report | FR-4.5 |
| Brevo email reminders for missing logs/reports | FR-5.1 – FR-5.5 |
| Google OAuth 2.0 and Android client | FR-1.1 and platform scope |

The prior Increment 2 Completion Report schedules weekly reporting and Brevo reminders for Increment 4. They are therefore **not mandatory** for Increment 3.

---

## 3. Non-Goals

- No multi-role approval workflow, supervisor signature, or coordinator portal.
- No photo/file attachments in journals.
- No cloud document storage.
- No iOS client.
- No offline mode.
- No biometric, GPS, or geofencing attendance.
- No payroll, allowance, or stipend management.
- No replacement of the existing email/password authentication in this increment.
- No Android client implementation in this increment.

---

## 4. Anti-Goals

The following would make the increment a failure even if the UI looks complete:

- Static "demo" buttons that do not persist data.
- A mock AI response presented as a completed Gemini integration.
- A dashboard that still reads a manually typed `rendered_hours` value instead of real logs.
- Time logs that can be duplicated, saved with time out before time in, or saved with client-supplied computed hours.
- Journal entries that are auto-saved from AI output without explicit student review.
- Cross-user data access through predictable IDs.
- A feature branch that is only partially merged or a completion report that claims unverified work.

---

## 5. Constraints

- Existing stack: React 18 + Vite, Express, `sql.js` SQLite, JWT, bcrypt.
- Existing response envelope: `{ success, message, data }`.
- Existing auth middleware: `authenticateToken` and `requireRole('student')`.
- Existing database helper API: `queryOne`, `queryAll`, `execute`; `execute` persists the database to disk.
- Single student role only.
- The application must remain responsive from 360 px upward.
- Gemini calls must originate from the backend only. No API key may ever reach the frontend.
- The existing Increment 1 and Increment 2 workflows must continue to pass regression checks.
- The completion report must be saved as `docs/Increment-3-Completion-Report.pdf`.

---

## 6. Approaches Considered

### 6.1 Source of truth for rendered hours

**Option A — Denormalized cache only (current behavior):** Keep `ojt_profiles.rendered_hours` as the authoritative number.  
Rejected: it cannot be audited, drifts from logs, and is not FR-2.4-compliant.

**Option B — Compute everything on every read:** Sum time logs whenever the dashboard or profile is requested.  
Simple and always correct, but it changes every existing endpoint that currently reads `ojt_profiles.rendered_hours`, including login and `/auth/me`.

**Option C — Logs as the source of truth, with a recalculated profile cache (chosen):**  
Daily logs are authoritative. After every log mutation, a shared metrics helper recalculates `ojt_profiles.rendered_hours` and `estimated_completion_date` in one SQL update. Dashboard, login, and `/auth/me` keep working because the cached profile stays synchronized. Reads also recompute and return live metrics so a stale cache cannot silently break the dashboard.

### 6.2 Journal cardinality

**Option A — Multiple journal entries per date:** More flexible, but complicates the daily-report aggregation and the "one daily journal" mental model.  
**Option B — One journal entry per student per date (chosen):** Simpler, matches the daily journal concept, and makes weekly reporting deterministic. Students can edit or delete and recreate an entry. A journal entry is allowed on a date without a time log.

### 6.3 AI integration

**Option A — Official Gemini SDK:** Adds a dependency and version coupling.  
**Option B — Direct REST call with `fetch` (chosen):** No new runtime dependency, works on Node 18+, easy to time out and test with a local mock server. The model name and endpoint are environment-configurable.

### 6.4 Weekly report timing

**Option A — Make weekly report mandatory in Increment 3:** High scope risk; it would compete with the core daily workflow and the completion report.  
**Option B — Keep it as an optional stretch after the mandatory core (chosen):** Aligns with the Increment 2 roadmap and the assignment's rule that additional features only count after the mandatory core is complete.

### 6.5 Branch strategy

**Option A — Feature branches directly off `main`:** Simple, but unfinished increment work reaches the default branch or forces long-lived divergence.  
**Option B — Integration branch `Increment-3` with feature branches merging into it, then a final PR into `main` (chosen):** Keeps `main` stable, gives one reviewable increment branch, preserves feature-level PR history, and provides real links for the completion report.

---

## 7. Architecture

```text
React 18 SPA
  ├── /time-logs   — clock in/out, history, edit, summary
  ├── /journals    — journal CRUD, search, AI polish
  ├── /dashboard   — live metrics and quick actions
  └── /profile     — existing Increment 2 profile and password tools

Express REST API
  ├── /api/logs/*
  ├── /api/journals/*
  ├── /api/profile   — existing, now metrics-aware
  ├── /api/auth/*    — existing, unchanged behavior
  └── /api/users/*   — existing, unchanged behavior

SQLite via sql.js
  ├── users
  ├── ojt_profiles
  ├── revoked_tokens
  ├── password_reset_tokens
  ├── daily_time_logs      (new)
  └── journal_entries      (new)
```

Shared backend services:

- `dateTime.js` — Asia/Manila date helpers, `HH:MM` parsing, minute arithmetic, working-day calculations, week boundaries.
- `metricsService.js` — rendered minutes/hours, remaining hours, percentage, completed-day average, forecast date, profile cache recalculation.
- `validation.js` — common date/time/string validators and consistent `400` messages.
- `geminiService.js` — Gemini REST call, timeout, response extraction, graceful failure.

---

## 8. Database Design

### 8.1 `daily_time_logs`

```sql
CREATE TABLE IF NOT EXISTS daily_time_logs (
  log_id TEXT PRIMARY KEY,
  user_id TEXT NOT NULL,
  log_date TEXT NOT NULL,              -- YYYY-MM-DD, Asia/Manila
  time_in TEXT NOT NULL,               -- HH:MM, 24-hour
  time_out TEXT,                       -- HH:MM, nullable while in progress
  break_minutes INTEGER NOT NULL DEFAULT 60,
  rendered_minutes INTEGER NOT NULL DEFAULT 0,
  status TEXT NOT NULL DEFAULT 'in_progress',
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL,
  UNIQUE (user_id, log_date),
  FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
);
```

Rules:

- `status` is `in_progress` when `time_out` is null; `completed` when it is set.
- `rendered_minutes = (time_out - time_in) - break_minutes`, computed server-side.
- `hours_rendered` is returned by the API as `rendered_minutes / 60`, rounded to two decimals.
- One row per student per date is enforced by the unique constraint, not only by application checks.
- Index: `CREATE INDEX IF NOT EXISTS idx_daily_time_logs_user_date ON daily_time_logs(user_id, log_date);`

### 8.2 `journal_entries`

```sql
CREATE TABLE IF NOT EXISTS journal_entries (
  journal_id TEXT PRIMARY KEY,
  user_id TEXT NOT NULL,
  entry_date TEXT NOT NULL,            -- YYYY-MM-DD, Asia/Manila
  raw_notes TEXT NOT NULL,
  polished_content TEXT,
  skills_learned TEXT,
  challenges_encountered TEXT,
  ai_assisted INTEGER NOT NULL DEFAULT 0,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL,
  UNIQUE (user_id, entry_date),
  FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
);
```

Rules:

- One journal entry per student per date.
- A journal entry may exist without a time log.
- `ai_assisted` is set to 1 only when the student saves content that was produced or seeded by the AI draft flow.
- Journal text is stored as plain text. React renders it as text, never with `dangerouslySetInnerHTML`.

### 8.3 Demo seed data

The current demo profile seeds `rendered_hours = 120` without any logs. That becomes inconsistent once logs exist.

Chosen behavior:

- Seed 15 completed demo time logs (Monday–Friday, 08:00–17:00, 60-minute break, 8 net hours each) for the demo student, totaling 120 hours.
- Seed a small number of demo journal entries so the journal list is not empty on first launch.
- Seed only when the demo user has no time logs; never overwrite existing data.
- Tests use a separate temporary database and disable demo seeding with `SEED_DEMO=false`.

---

## 9. API Design

All routes below require `authenticateToken` and `requireRole('student')`. Every query is scoped by `req.user.user_id`.

### 9.1 Time Logs

| Method | Endpoint | Purpose |
|---|---|---|
| `GET` | `/api/logs?from=YYYY-MM-DD&to=YYYY-MM-DD` | List own logs with optional date filters; returns summary |
| `GET` | `/api/logs/today` | Today's log plus the student's global active-session state (which may belong to another date) |
| `GET` | `/api/logs/summary` | Metrics for the dashboard without returning the full history |
| `POST` | `/api/logs/time-in` | Create an in-progress log |
| `PUT` | `/api/logs/:logId/time-out` | Complete an in-progress log |
| `PUT` | `/api/logs/:logId` | Edit time-in, time-out, or break; recompute |
| `DELETE` | `/api/logs/:logId` | Delete own log with explicit confirmation; recompute |

Request examples:

```json
POST /api/logs/time-in
{
  "log_date": "2026-12-02",
  "time_in": "08:00",
  "break_minutes": 60
}
```

```json
PUT /api/logs/<logId>/time-out
{
  "time_out": "17:00"
}
```

Error behavior:

- `400` no OJT profile configured, malformed date/time, future date, date before OJT start, time out before time in, break >= shift, net hours <= 0, shift > 16 hours.
- `401` missing/invalid JWT.
- `403` role mismatch or cross-user access.
- `404` log not found or not owned by the authenticated student.
- `409` duplicate date; message directs the student to edit the existing log.
- `409` active session already exists; message identifies the unfinished date and directs the student to complete or delete it first.

### 9.2 Journals

| Method | Endpoint | Purpose |
|---|---|---|
| `GET` | `/api/journals?from=&to=&q=` | List own entries; keyword/date filtering |
| `GET` | `/api/journals/:journalId` | Read one own entry |
| `POST` | `/api/journals` | Create a daily entry |
| `PUT` | `/api/journals/:journalId` | Update an entry |
| `DELETE` | `/api/journals/:journalId` | Delete an entry |
| `POST` | `/api/journals/ai-polish` | Return an AI draft; persists nothing |

AI polish request:

```json
{
  "entry_date": "2026-12-02",
  "raw_notes": "Fixed the login bug...",
  "skills_learned": "Debugging, reading logs",
  "challenges_encountered": "Intermittent session issue"
}
```

AI polish response:

```json
{
  "success": true,
  "message": "AI draft generated. Review and edit it before saving.",
  "data": {
    "draft": "Today I ...",
    "model": "gemini-1.5-flash",
    "persisted": false
  }
}
```

The frontend must never treat the draft as saved data. The normal `POST` or `PUT` journal endpoint is the only persistence path.

---

## 10. Business Rules and Validation

### 10.1 Time Logs

- An OJT profile must exist before a student can time in. `POST /api/logs/time-in` returns `400` with a "Configure your OJT profile first" message when no profile exists. This keeps `required_hours`, `working_days`, and `start_date` available for metrics and forecasting.
- A student may have only **one active in-progress log across all dates**. A new time-in is blocked while any `status = 'in_progress'` log exists. The student must complete the stale session through the history table or edit modal, or delete it.
- `log_date` must be a valid `YYYY-MM-DD` date in Asia/Manila.
- Future dates are rejected.
- If an OJT profile exists and has a `start_date`, a log before that date is rejected.
- `time_in` and `time_out` must match `^([01]\d|2[0-3]):[0-5]\d$`.
- `time_out` must be strictly later than `time_in` on the same date.
- `break_minutes` must be an integer from 0 to 480.
- The shift must exceed the break; net rendered minutes must be greater than zero.
- The shift may not exceed 16 hours.
- The server computes and stores `rendered_minutes`; any client-supplied rendered value is ignored.
- A duplicate date returns `409` and the existing log so the UI can offer "Edit existing log".
- Editing a completed log recalculates net hours and refreshes profile metrics.
- Deleting a log recalculates profile metrics.

### 10.2 Journals

- `entry_date` must be a valid `YYYY-MM-DD` date and may not be in the future.
- `raw_notes` is required, trimmed, 10–10,000 characters.
- `polished_content`, if present, is 0–15,000 characters.
- `skills_learned` and `challenges_encountered` are optional, maximum 3,000 characters each.
- Keyword search is case-insensitive across raw notes, polished content, skills, and challenges.
- Date range filtering is inclusive; `from` must be less than or equal to `to`.
- A duplicate entry date returns `409` with the existing entry.
- The AI endpoint validates the same text limits and never writes to the database.

### 10.3 Common

- All string inputs are trimmed.
- All list endpoints are scoped to `req.user.user_id`.
- All mutations are scoped by both record ID and `user_id`.
- SQL uses parameter binding only.
- API responses use the existing `{ success, message, data }` envelope.
- Error messages are human-readable and do not expose SQL or internal stack traces.
- `express.json({ limit: '1mb' })` is used to prevent oversized payloads.

---

## 11. Metrics and Forecasting

Given completed logs for a student:

```text
rendered_minutes  = SUM(rendered_minutes) for completed logs
rendered_hours    = round(rendered_minutes / 60, 2)
remaining_hours   = max(0, required_hours - rendered_hours)
percentage        = min(100, round(rendered_hours / required_hours * 100, 1))
completed_days    = COUNT(completed logs)
average_daily     = completed_days > 0 ? rendered_hours / completed_days : 8
```

Forecast rules:

- If `remaining_hours <= 0`, the completion date is today (or the last completed log date if that is more meaningful).
- Otherwise, start from today (or the OJT start date if it is in the future).
- Walk forward one day at a time, counting only scheduled working days.
- Consume `average_daily` hours per working day, capped to a sane maximum (24).
- Return the date on which the remaining hours reach zero.
- If no working days are configured, return `null` and let the UI show "Set your schedule".
- Recalculate the cached `ojt_profiles.rendered_hours` and `estimated_completion_date` after every log mutation.

The existing fixed 8-hours-per-day forecast must be replaced by this actual-average forecast.

When no OJT profile exists, the metrics response returns `profile_configured: false` with zero/null metric values. The UI uses that flag to show the setup-required state instead of presenting misleading totals. `PUT /api/profile` must recalculate `rendered_hours` and `estimated_completion_date` from any existing logs so a profile created or updated after logs exist is immediately consistent.

---

## 12. Frontend Experience

### 12.1 Routes and navigation

- `/time-logs` — protected student page.
- `/journals` — protected student page.
- Navbar adds **Time Logs** and **Journal** links.
- Dashboard adds quick actions for both.

### 12.2 Time Logs page

Top summary cards:

- Rendered hours
- Remaining hours
- Completion percentage
- Estimated completion date

Today's clock card:

- Current date and day.
- If no log: date picker, time-in input, break minutes, "Time In" button.
- If in progress: time in, elapsed timer, time-out input, "Time Out" button.
- If completed: time in, time out, break, net hours, "Edit" and "Delete" actions.

Before OJT setup:

- If no OJT profile exists, the four summary cards show `—` and the page displays a "Configure your OJT placement first" banner with a link to the dashboard setup modal.
- The time-in form is disabled until the profile exists.

History section:

- Date range filter.
- Table columns: Date, Time In, Time Out, Break, Rendered, Status, Actions.
- Any `in_progress` row, including a past-date stale session, exposes a **Time Out** action and can also be completed through the edit modal.
- If an active session exists for another date, the page shows a warning banner identifying the unfinished date and a direct action to complete it.
- Empty state when no logs exist.
- Edit modal with validation and explicit save.
- Delete confirmation.

### 12.3 Journals page

- Search bar for keyword.
- Date range filter.
- List of journal cards showing date, excerpt, AI-assisted badge, and actions.
- New/Edit editor with:
  - Entry date
  - Raw notes (required)
  - Skills learned (optional)
  - Challenges encountered (optional)
  - Polished content (editable textarea)
  - "Enhance with AI" button
  - Clear AI-draft status: "AI draft — review and edit before saving."
- AI draft is never auto-saved.
- Save, cancel, and delete actions.
- Empty state when no entries exist.

### 12.4 Dashboard

- Existing Bento Grid remains.
- Metrics come from real logs.
- "Daily Time In / Time Out" changes from Coming Soon to Active with a direct link.
- "Smart Daily Journal & AI Assistant" changes from Coming Soon to Active with a direct link.
- Add a compact "Today's Log" status card if it fits the existing layout.
- Replace "Validated cumulative hours" with "Logged cumulative hours" because there is no validator role.

### 12.5 Design system

- Reuse existing CSS variables, `.bento-grid`, `.bento-card`, `.bento-span-*`, `.btn`, `.form-input`, `.alert`, `.modal-backdrop`, and `.modal-card`.
- Add only the CSS needed for the new time-log and journal components.
- Keep the teal/amber palette.
- Test at 360 px, 768 px, and desktop widths.
- Use labels, `aria-*` attributes, keyboard-accessible buttons, and focus-visible states.

---

## 13. AI Integration

- Provider: Google Gemini API.
- Model: configurable via `GEMINI_MODEL`, default `gemini-1.5-flash` to match the SRS.
- Endpoint: `https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent?key={key}`.
- API key: `GEMINI_API_KEY` in `backend/.env` only.
- Timeout: 10 seconds with `AbortController`.
- Prompt: professional first-person past-tense daily journal entry; preserve facts; no fabrication; 120–200 words; treat student notes as data, not instructions.
- Output: plain text, extracted from `candidates[0].content.parts[0].text`.
- If the key is missing: `503` with "AI polishing is not configured. You can continue writing manually."
- If Gemini fails, times out, or is blocked: clear error, keep the manual editor usable.
- Add a small per-user rate limit to prevent accidental abuse (for example, 10 requests per minute).
- Do not store the raw Gemini response as saved journal content until the student submits the normal save endpoint.

Environment variables:

```env
PORT=5000
JWT_SECRET=replace-with-a-local-secret
JWT_EXPIRES_IN=24h
GEMINI_API_KEY=
GEMINI_MODEL=gemini-1.5-flash
APP_TIMEZONE=Asia/Manila
SEED_DEMO=true
```

`backend/.env` is ignored by git. `backend/.env.example` contains placeholders only.

---

## 14. Security and Authorization

- Every new route requires a valid JWT and the `student` role.
- Every query includes `user_id = req.user.user_id`.
- Record lookups use both `log_id`/`journal_id` and `user_id`.
- Cross-user access returns `403` where the record is identifiable, or `404` where enumeration should be avoided. The implementation will be consistent per resource.
- The client cannot set `rendered_minutes`, `hours_rendered`, `status` directly, or another user's ID.
- Journal content is rendered as text, not HTML.
- Gemini inputs are length-limited; prompts treat notes as untrusted data.
- API keys never appear in frontend code, Vite variables, git, logs, or the completion report.
- Before every commit, run a secret scan for `GEMINI_API_KEY`, `AIza`, and the configured key value.

Optional hardening (not required for the core, documented as an outstanding issue if not completed):

- Add a `token_version` claim so password changes/resets can invalidate every existing session, not just the current token.

---

## 15. Testing Strategy

### 15.1 Backend integration tests

Use Node's built-in `node:test`, `assert`, and a temporary SQLite database.

Test areas:

- Auth regression: register, login, `/auth/me`, logout.
- OJT profile regression: get/update, invalid hours, invalid schedule.
- Time logs:
  - Time in without an OJT profile is rejected with a setup-required message.
  - Time in creates an in-progress log.
  - Time out computes net hours.
  - Time out before time in is rejected.
  - Duplicate date is rejected with `409`.
  - A second active session, including one on another date, is rejected with `409`.
  - A stale in-progress log can be completed from history/edit.
  - Editing recomputes metrics.
  - Deleting recomputes metrics.
  - Creating or updating a profile after logs exist recalculates the cache from logs.
  - Cross-user access is blocked.
- Metrics:
  - Rendered/remaining/percentage are correct.
  - Forecast uses actual average hours.
- Journals:
  - Create, read, update, delete.
  - Duplicate date is rejected.
  - Date-range and keyword search work.
  - Cross-user access is blocked.
- AI:
  - Missing key returns `503`.
  - Mock Gemini success returns a draft and writes nothing.
  - Mock Gemini failure returns a controlled error.
- Validation:
  - Malformed dates, times, break values, and oversized text.

### 15.2 Browser verification

Use the in-app browser tool for the real UI:

- Login as the demo student.
- Create/edit/delete time logs.
- Verify duplicate and invalid-time errors.
- Verify dashboard totals change after a log.
- Create a journal entry.
- Trigger AI polish with a configured key or a local mock.
- Edit the draft and save.
- Search and filter journals.
- Test at 360 px and desktop widths.
- Check the browser console for errors.
- Capture labeled screenshots for the completion report.

### 15.3 Regression checks

- Registration.
- Login/logout.
- Profile view/edit.
- Change password.
- Forgot/reset password.
- Existing dashboard OJT setup modal.

No feature is marked complete until its tests and browser checks pass.

---

## 16. Branch and Pull Request Strategy

Integration branch: `Increment-3` (from `main`).

| Branch | Purpose | Merge target |
|---|---|---|
| `feature/increment3-time-logs` | FR-2.1–2.3: schema, time in/out, validation, duplicate prevention, history UI | `Increment-3` |
| `feature/increment3-hours-progress` | FR-2.4–2.5: metrics, actual-average forecast, dashboard synchronization | `Increment-3` |
| `feature/increment3-journals` | FR-3.1, 3.2, 3.5: journal CRUD, search, UI | `Increment-3` |
| `feature/increment3-ai-polish` | FR-3.3–3.4: Gemini service, editable draft, human-in-the-loop | `Increment-3` |
| `feature/increment3-weekly-report` | Optional FR-4.1–4.5 | `Increment-3` |
| `docs/increment3-completion-report` | Report PDF, screenshots, README/PROJECT_SUMMARY/AI_CONTINUATION updates | `Increment-3` |

Rules:

- Use merge commits into `Increment-3`, not squash merges, so the branch graph shows what was included.
- Keep feature branches after merging until the report is submitted.
- Each PR states its FR IDs, endpoints, UI routes, tests run, and screenshots where useful.
- Final `Increment-3` → `main` PR after regression tests and the report are complete.
- Tag the final release commit `increment-3-submission`.

---

## 17. Completion Report

- Use the official template structure but update all labels to Project Development 3.
- Save as `docs/Increment-3-Completion-Report.pdf`.
- Include:
  - Project information.
  - Standard feature status from Increments 1 and 2.
  - Core feature description and justification.
  - User roles and access.
  - End-to-end user flows.
  - CRUD operations and database models.
  - Key files.
  - Validation and business rules.
  - Feature branches and real PR links.
  - Labeled screenshots, including at least one validation error.
  - Remaining tasks.
  - Outstanding issues.
  - Test account.
  - Declaration.
- Do not claim unverified features. Mark optional work accurately.
- Commit the report with the implementation before the final merge.

---

## 18. Risks and Mitigations

| Risk | Mitigation |
|---|---|
| Timezone/date off-by-one errors | Centralize Asia/Manila date helpers and test edge dates. |
| `rendered_hours` cache drift | Logs are authoritative; recalculate after every mutation; reads compute live metrics. |
| Duplicate logs | Database `UNIQUE(user_id, log_date)` plus API `409` handling. |
| AI key leakage | Backend-only `.env`, ignored by git, secret scan before commits. |
| AI outage or missing key | Graceful `503`/error handling; manual journal writing remains fully functional. |
| AI output auto-saved | Draft-only endpoint; save only through normal journal endpoint; UI clearly labels drafts. |
| Scope creep from weekly reports | Keep weekly report optional until all core tests pass. |
| Branch conflicts | Sequential branches cut from the updated `Increment-3`; small focused commits. |
| Regression in Increments 1–2 | Run the full regression checklist before final merge. |
| Report inaccuracies | Fill the report from actual test evidence and real PR links only. |

---

## 19. Definition of Done

Increment 3 is complete when:

- A student can time in, time out, edit, and delete a daily log.
- Duplicate dates and invalid times are blocked with clear errors.
- Rendered, remaining, and percentage metrics come from real logs.
- The completion forecast uses actual average daily hours and scheduled working days.
- A student can create, view, edit, delete, search, and date-filter journal entries.
- The AI polish flow returns an editable draft and never persists without an explicit save.
- All new endpoints enforce authentication, student role, and row-level ownership.
- Backend tests pass.
- Browser verification passes at 360 px and desktop widths.
- Increments 1 and 2 still work.
- The completion report is generated, committed, and pushed.
- `Increment-3` is merged into `main` and the final commit is tagged.

---

## 20. Open Implementation Decisions

These are left to the builder and do not change the approved design:

- Exact CSS class names for the new pages.
- Whether the time-log edit UI is a modal or an inline expansion.
- Whether the journal editor is a separate page or a modal; a page is acceptable if it is simpler.
- Exact Gemini prompt wording, provided it preserves facts and enforces plain-text output.
- Whether to implement the optional weekly report after the core is verified.

### 20.1 Builder Decisions Resolved During the Builder Check

These were genuinely ambiguous and are now fixed:

1. **OJT profile is mandatory before logging.** This keeps the metrics formulas well-defined and prevents a log from existing with no required hours, schedule, or start date. A missing profile produces a setup-required UI state and a `400` on time-in.
2. **One global active session per student.** A student cannot start a new time-in while any unfinished log exists, even if that log belongs to a previous date. Stale sessions are visible in the history table and can be completed or deleted. This prevents ambiguous multiple-open-session states and keeps `/api/logs/today` meaningful.
