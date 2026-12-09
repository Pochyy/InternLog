# InternLog: Project Summary & Technical Documentation

**Repository:** `https://github.com/Pochyy/InternLog.git`  
**Course:** IT342 — Systems Integration and Architecture 1  
**Project Name:** InternLog: A Smart OJT Journal and Hours Tracking System  
**Current Milestone:** Increment 4 + Hardening — Weekly Reports, Reminders, Google Sign-In, Android Client, and Submission Hardening  
**Last Updated:** December 6, 2026

---

## 1. Executive Summary

**InternLog** is a web-based On-the-Job Training (OJT), practicum, and internship management platform for the **Registered OJT Student** role.

The system replaces paper logbooks and fragmented notes with:

- daily time in/time out logging,
- automatic rendered-hours computation,
- live progress and completion forecasting,
- daily journal CRUD with keyword/date search,
- Gemini-assisted journal polishing with mandatory human review,
- editable weekly reports with real PDF export,
- Brevo transactional reminders with duplicate protection,
- Google sign-in on web and Android,
- and a native Android client with the full student workflow.

Increment 4 extends the completed Increment 1–3 foundation without changing the single-role scope defined by the approved SRS.

---

## 2. Technology Stack & Architecture

### 2.1 Architectural Pattern

Decoupled client-server REST architecture:

- **Frontend:** React 18 single-page application built with Vite.
- **Backend:** Node.js and Express REST API.
- **Database:** Relational SQLite via `sql.js`, persisted to `backend/data/internlog.db`.
- **AI:** Google Gemini REST API, backend-only.
- **Testing:** Node built-in test runner and Supertest.

```text
React 18 SPA (Vite)                    Android (Kotlin + Compose)
  ├── Auth, profile, OJT setup          ├── Auth, dashboard, OJT setup
  ├── Time Logs workspace               ├── Time logs with history edit/delete
  ├── Journal + AI draft review         ├── Journals + editable AI draft
  ├── Weekly reports + PDF              ├── Weekly reports + PDF share
  └── Bento Grid dashboard              └── Profile + password rotation

HTTP / REST API (JSON)
Authorization: Bearer <JWT>

Express.js API
  ├── authenticateToken + requireRole('student')
  ├── authController (+ Google OAuth) / userController / profileController
  ├── logController / journalController
  ├── reportController / reminderController
  ├── metricsService / geminiService
  ├── reportService / pdfService
  ├── emailService / reminderService
  └── googleAuthService

SQLite via sql.js
  ├── users (google_id unique)
  ├── ojt_profiles
  ├── revoked_tokens
  ├── password_reset_tokens
  ├── daily_time_logs
  ├── journal_entries
  ├── weekly_reports
  └── notification_logs
```

### 2.2 Tech Stack

| Domain | Technology / Library | Description |
| :--- | :--- | :--- |
| Frontend | React `^18.3.1` | Declarative UI |
| Build tool | Vite `^5.4.2` | Development server and production build |
| Routing | React Router DOM `^6.26.2` | Protected SPA routes |
| Styling | Vanilla CSS | Bento Grid, teal/amber design system |
| Backend | Node.js `>=18` | Server runtime |
| API | Express `^4.19.2` | REST API |
| Database | `sql.js` `^1.10.3` | SQLite with file persistence |
| Passwords | `bcryptjs` `^2.4.3` | 10-round salted hashing |
| Sessions | `jsonwebtoken` `^9.0.2` | JWT issuance and verification |
| AI | Google Gemini REST API | Journal polishing and weekly summaries (`gemini-3.5-flash-lite`) |
| Email | Brevo transactional API | Unlogged-day and pending-report reminders |
| PDF | PDFKit `^0.17.2` | A4 weekly report export |
| Android | Kotlin 2.2.21, Compose BOM 2026.01.00, Retrofit 2.11, OkHttp 4.12, DataStore 1.1.7 | Native student client |
| Backend tests | Node test runner + Supertest `^7` | Integration and regression tests |

---

## 3. Database Schema

### 3.1 `users`

```sql
CREATE TABLE users (
  user_id TEXT PRIMARY KEY,
  google_id TEXT UNIQUE,
  email TEXT UNIQUE NOT NULL,
  full_name TEXT NOT NULL,
  password_hash TEXT NOT NULL,
  role TEXT NOT NULL DEFAULT 'student',
  profile_picture_url TEXT,
  student_id_number TEXT,
  contact_number TEXT,
  academic_program TEXT,
  created_at TEXT NOT NULL,
  updated_at TEXT,
  last_login_at TEXT,
  token_version INTEGER NOT NULL DEFAULT 0
);
```

`token_version` is embedded in every session JWT. Password changes and resets increment it, which invalidates all older tokens.

### 3.2 `ojt_profiles`

```sql
CREATE TABLE ojt_profiles (
  profile_id TEXT PRIMARY KEY,
  user_id TEXT UNIQUE NOT NULL,
  company_name TEXT NOT NULL,
  required_hours REAL NOT NULL DEFAULT 300,
  rendered_hours REAL NOT NULL DEFAULT 0,
  start_date TEXT NOT NULL,
  working_days TEXT NOT NULL,
  estimated_completion_date TEXT,
  updated_at TEXT NOT NULL,
  FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
);
```

`rendered_hours` and `estimated_completion_date` act as a cache; completed time logs are the source of truth.

### 3.3 `revoked_tokens`

```sql
CREATE TABLE revoked_tokens (
  token TEXT PRIMARY KEY,
  revoked_at TEXT NOT NULL,
  expires_at TEXT
);
```

`expires_at` mirrors the JWT expiry so cleanup can prune rows once the token can no longer authenticate.

### 3.3.1 Token cleanup

Revoked rows are deleted at startup and every six hours. Legacy rows without an expiry are removed after seven days.

### 3.4 `password_reset_tokens`

```sql
CREATE TABLE password_reset_tokens (
  reset_id TEXT PRIMARY KEY,
  user_id TEXT NOT NULL,
  token_hash TEXT UNIQUE NOT NULL,
  expires_at TEXT NOT NULL,
  used_at TEXT,
  created_at TEXT NOT NULL,
  FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
);
```

### 3.5 `daily_time_logs`

```sql
CREATE TABLE daily_time_logs (
  log_id TEXT PRIMARY KEY,
  user_id TEXT NOT NULL,
  log_date TEXT NOT NULL,
  time_in TEXT NOT NULL,
  time_out TEXT,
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

- `status` is `in_progress` or `completed`.
- `rendered_minutes = (Time Out - Time In) - break_minutes`.
- One log per student per date.
- Only one in-progress session per student across all dates.

### 3.6 `journal_entries`

```sql
CREATE TABLE journal_entries (
  journal_id TEXT PRIMARY KEY,
  user_id TEXT NOT NULL,
  entry_date TEXT NOT NULL,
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

### 3.7 `weekly_reports`

```sql
CREATE TABLE weekly_reports (
  report_id TEXT PRIMARY KEY,
  user_id TEXT NOT NULL,
  week_start TEXT NOT NULL,
  week_end TEXT NOT NULL,
  total_minutes INTEGER NOT NULL DEFAULT 0,
  summary TEXT NOT NULL,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL,
  UNIQUE (user_id, week_start),
  FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
);
CREATE INDEX idx_weekly_reports_user_week ON weekly_reports(user_id, week_start);
```

Weeks are Monday-based. `total_minutes` counts completed logs inside the week, and one saved report exists per student-week.

### 3.8 `notification_logs`

```sql
CREATE TABLE notification_logs (
  notification_id TEXT PRIMARY KEY,
  user_id TEXT NOT NULL,
  notification_type TEXT NOT NULL,
  reference_date TEXT NOT NULL,
  sent_at TEXT,
  status TEXT NOT NULL,
  provider_message_id TEXT,
  error_message TEXT,
  UNIQUE (user_id, notification_type, reference_date),
  FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
);
CREATE INDEX idx_notification_logs_user_type
  ON notification_logs(user_id, notification_type, reference_date);
```

`status` is `pending`, `sent`, or `failed`. Failed and pending rows retry; sent rows are terminal.

### 3.9 Google identity

`users.google_id` is unique for new databases and receives a partial unique index (`WHERE google_id IS NOT NULL`) on migrated databases. The column is never returned by the API.

### 3.10 ERD

```mermaid
erDiagram
    users ||--o| ojt_profiles : "configures"
    users ||--o{ revoked_tokens : "revokes on logout"
    users ||--o{ password_reset_tokens : "requests recovery"
    users ||--o{ daily_time_logs : "records"
    users ||--o{ journal_entries : "writes"
    users ||--o{ weekly_reports : "saves"
    users ||--o{ notification_logs : "receives"

    users {
        TEXT user_id PK
        TEXT email UK
        TEXT full_name
        TEXT password_hash
        TEXT role
        TEXT student_id_number
        TEXT contact_number
        TEXT academic_program
        TEXT created_at
        TEXT updated_at
        TEXT last_login_at
    }

    ojt_profiles {
        TEXT profile_id PK
        TEXT user_id FK, UK
        TEXT company_name
        REAL required_hours
        REAL rendered_hours
        TEXT start_date
        TEXT working_days
        TEXT estimated_completion_date
        TEXT updated_at
    }

    weekly_reports {
        TEXT report_id PK
        TEXT user_id FK
        TEXT week_start
        TEXT week_end
        INTEGER total_minutes
        TEXT summary
        TEXT created_at
        TEXT updated_at
    }

    notification_logs {
        TEXT notification_id PK
        TEXT user_id FK
        TEXT notification_type
        TEXT reference_date
        TEXT status
        TEXT sent_at
        TEXT provider_message_id
        TEXT error_message
    }

    daily_time_logs {
        TEXT log_id PK
        TEXT user_id FK
        TEXT log_date
        TEXT time_in
        TEXT time_out
        INTEGER break_minutes
        INTEGER rendered_minutes
        TEXT status
        TEXT created_at
        TEXT updated_at
    }

    journal_entries {
        TEXT journal_id PK
        TEXT user_id FK
        TEXT entry_date
        TEXT raw_notes
        TEXT polished_content
        TEXT skills_learned
        TEXT challenges_encountered
        INTEGER ai_assisted
        TEXT created_at
        TEXT updated_at
    }
```

---

## 4. API Specification

Base URL: `http://localhost:5000/api`

### 4.1 Authentication

| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/health` | Public | Health status |
| `POST` | `/auth/register` | Public | Register student |
| `POST` | `/auth/login` | Public | Login and receive JWT |
| `POST` | `/auth/logout` | Student | Revoke token |
| `GET` | `/auth/me` | Student | Current user and live OJT metrics |
| `PUT` | `/auth/change-password` | Student | Change password and rotate JWT |
| `POST` | `/auth/forgot-password` | Public | Create reset token |
| `GET` | `/auth/verify-reset-token` | Public | Validate reset token |
| `POST` | `/auth/reset-password` | Public | Consume reset token |
| `GET` | `/auth/google/url` | Public | Consent URL plus signed state |
| `POST` | `/auth/google` | Public | Web code or Android ID-token sign-in |

### 4.2 Profile and OJT Placement

| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/users/profile` | Student | Own student profile |
| `PUT` | `/users/profile` | Student | Update own student profile |
| `GET` | `/users/:userId` | Student | Own profile only (`403` otherwise) |
| `PUT` | `/users/:userId` | Student | Own profile only (`403` otherwise) |
| `GET` | `/profile` | Student | OJT profile and live metrics |
| `PUT` | `/profile` | Student | Create or update OJT profile |

### 4.3 Time Logs

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/logs?from=&to=&page=&limit=` | Own logs, summary, and pagination metadata |
| `GET` | `/logs/today` | Today's log and active-session state |
| `GET` | `/logs/summary` | Live metrics and active session |
| `POST` | `/logs/time-in` | Create an in-progress log |
| `PUT` | `/logs/:logId/time-out` | Complete a log |
| `PUT` | `/logs/:logId` | Edit a log and recompute |
| `DELETE` | `/logs/:logId` | Delete a log and recompute |

### 4.4 Journals

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/journals?q=&from=&to=&page=&limit=` | Search and filter own journals with pagination |
| `POST` | `/journals` | Create a journal entry |
| `GET` | `/journals/:journalId` | Read own journal |
| `PUT` | `/journals/:journalId` | Update own journal |
| `DELETE` | `/journals/:journalId` | Delete own journal |
| `POST` | `/journals/ai-polish` | Return an editable Gemini draft; no persistence |

### 4.5 Weekly Reports

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/reports/weeks?page=&limit=` | OJT weeks with totals, saved state, and pagination |
| `GET` | `/reports/weekly?week_start=` | Daily rows, journal excerpts, saved report |
| `POST` | `/reports/weekly/summarize` | Gemini summary draft; no persistence |
| `POST` | `/reports/weekly` | Create/upsert the saved report |
| `PUT` | `/reports/weekly/:reportId` | Update summary; week cannot change |
| `GET` | `/reports/weekly/:reportId/pdf` | A4 PDF download |

### 4.6 Reminders

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `POST` | `/reminders/run` | Self-scoped reminder check; no body input |

---

## 5. Metrics and Forecast

```text
rendered_minutes = SUM(rendered_minutes) for completed logs
rendered_hours   = round(rendered_minutes / 60, 2)
remaining_hours  = max(0, required_hours - rendered_hours)
percentage       = min(100, round(rendered_hours / required_hours * 100, 1))
completed_days   = COUNT(completed logs)
average_daily    = completed_days > 0 ? rendered_hours / completed_days : 8
```

The completion forecast:

1. Starts from today or the future OJT start date.
2. Walks forward one day at a time.
3. Counts only configured working days.
4. Consumes the actual average daily hours per working day.
5. Returns the date on which remaining hours reach zero.
6. Returns `null` when no working days are configured.

The profile cache is recalculated after every time-log create, update, or delete, and after the OJT profile is created or updated.

---

## 6. Frontend Architecture

### Routes

- `/login`
- `/register`
- `/forgot-password`
- `/reset-password`
- `/dashboard` — protected student route
- `/time-logs` — protected student route
- `/journals` — protected student route
- `/reports` — protected student route
- `/profile` — protected student route
- `/auth/google/callback` — public Google callback

### Android Client

- Package `com.internlog.app`, minSdk 26, targetSdk/compileSdk 36.
- `data/`: Retrofit `ApiService`, exact DTOs, `AuthInterceptor`, `UnauthorizedInterceptor`, `SessionManager` (DataStore), repositories returning `Result`, `safeApiCall`/`safeBinaryCall`.
- `ui/`: stateless `XContent` + stateful `XScreen` per feature, one `AppViewModelFactory`, Compose Navigation, five-tab authenticated scaffold.
- Debug-only cleartext network config; release has no cleartext permission.
- PDFs are written to `cache/reports` and shared through `FileProvider` (`applicationId.fileprovider`).

### Design System

- Bento Grid dashboard cards.
- Productivity Teal and Warm Amber palette.
- Split-screen authentication pages.
- Responsive from 360 px upward.
- Reusable form, alert, modal, table, badge, and Bento styles.
- New pages reuse the existing design tokens rather than introducing a separate visual system.

### Time Logs UI

- Summary cards: rendered, remaining, completion, estimated completion.
- Today's attendance card with time in/out and active timer.
- OJT setup-required state.
- Stale-session warning.
- Attendance history with date filters.
- Edit modal, delete confirmation, duplicate-date error, and invalid-time error.

### Journal UI

- Keyword search and date-range filter.
- Journal cards with excerpts, skills, challenges, and AI-assisted badge.
- Editor for date, raw notes, skills, challenges, and polished content.
- Enhance with AI button.
- AI draft badge and human-review warning.
- Draft is persisted only through Save Journal Entry.

---

## 7. Security

- bcrypt password hashing with 10 salt rounds.
- JWT authentication and logout revocation.
- `student` RBAC on all protected routes.
- Row-level ownership checks on profile, log, and journal records.
- Parameterized SQL queries and atomic temp-file persistence.
- `token_version` invalidates all sessions after password change/reset; revoked tokens are pruned after expiry.
- CORS allowlist and per-IP rate limits on `/api` and `/api/auth`.
- Server-side computed rendered minutes; clients cannot submit hours.
- Date, time, break, text-length, and future-date validation.
- Backend-only Gemini and Brevo keys; Google client secret never leaves the backend.
- Google OAuth state is a signed 10-minute JWT; ID tokens are audience-checked and verified against Google tokeninfo.
- Weekly reports and reminders are scoped by `req.user.user_id`; cross-user report access returns `404`.
- PDF text is sanitized to printable ASCII before PDFKit rendering, avoiding font failures and accidental glyph leakage.
- Rate limiting on AI requests.
- Runtime database, `backend/.env`, `frontend/.env.local`, and `android/local.properties` are ignored by git.

Known limitation: password reset/change revokes the current token but not every other active session. A future `token_version` claim is recommended.

---

## 8. Testing

### Automated

- `backend/tests/dateTime.test.js` — Asia/Manila date and time utilities.
- `backend/tests/increment3.test.js` — time logs, metrics, journals, AI endpoint, authorization.
- `backend/tests/regression.test.js` — Increments 1 and 2 regression coverage.
- `backend/tests/reports.test.js` — week aggregation, validation, scoping, AI draft, save/update, PDF bytes.
- `backend/tests/reminders.test.js` — Brevo mock sends, duplicates, failures, disabled mode, weekly reminders.
- `backend/tests/googleAuth.test.js` — OAuth URL, code exchange, audiences, linking, config gaps.
- `backend/tests/hardening.test.js` — CORS, rate limits, token versions, cleanup, transactions, scheduler lock, pagination.

Current suites: **80 backend tests**, **3 frontend tests**, **16 Android JVM tests**, and **16 Android instrumented Compose tests** all passing.

### Browser Verification

- Login and dashboard.
- OJT setup modal.
- Time in, time out, edit, delete, duplicate-date error, invalid time-out error.
- Journal create, edit, delete, duplicate-date error, keyword search, date filter.
- AI draft review, editable output, no persistence before Save, saved AI-assisted badge.
- Profile view/edit regression.
- Responsive checks at 360 px and desktop widths.
- Console checks with only expected HTTP validation errors.

### Increment 4 Verification

- Live Gemini weekly summary call: success, model `gemini-3.5-flash-lite`, 534-character draft, unpersisted.
- Live Brevo send: HTTP 201 with a provider message id.
- Web reports: week totals, editable summary, save, real PDF download (`%PDF`, 3.1 KB).
- 360 px reports layout: no page overflow; table scrolls inside its wrapper; buttons stack full width.
- Android on the API 36 emulator: login, dashboard, OJT setup edit, time in/out, history edit/delete, journal create/search/date filter/AI draft/save/delete, profile save, reports detail/save, PDF share sheet.
- Android AI was verified through the real backend paired with a local Gemini-compatible mock.
- Google web live sign-in reached Google's consent screen but could not complete because the automation browser has no signed-in Google account; callback error states were verified and automated tests mock Google endpoints.
- Android Google Sign-In is complete: Credential Manager requests an ID token with the public web client as `serverClientId`, the backend exchanges it, and the same account is reused on repeat sign-in. Live-verified on a physical Galaxy S23 Ultra (Android 16, Play Services); password login for the Google-only account returns `401`.

---

## 9. Implementation Status vs Roadmap

| Increment | Feature | Status |
| :--- | :--- | :--- |
| 1 | Registration, login, logout, JWT, RBAC | Complete |
| 1 | OJT onboarding, dashboard, forecasting foundation | Complete |
| 2 | Student profile management | Complete |
| 2 | Change password | Complete |
| 2 | Forgot/reset password | Complete |
| 3 | Daily time in/time out | Complete |
| 3 | Duplicate prevention and edit/delete | Complete |
| 3 | Live metrics and actual-average forecast | Complete |
| 3 | Journal CRUD and search | Complete |
| 3 | Gemini AI polish with human review | Complete; live AI requires `GEMINI_API_KEY` |
| 3 | Increment 3 completion report | `docs/Increment-3-Completion-Report.pdf` |
| 4 | Weekly report compilation and editable AI summary | Complete |
| 4 | Saved weekly report and PDF export | Complete |
| 4 | Brevo reminders with duplicate prevention | Complete; disabled locally |
| 4 | Google OAuth 2.0 web sign-in | Complete; live check blocked at Google sign-in |
| 4 | Android client (student workflow) | Complete |
| 4 | Android Google Sign-In | Complete; live-verified on a physical device |
| 4 | Increment 4 status report | `docs/Remaining-Features-Report.md` |
| Hardening | CORS, rate limits, transactions, token versions, pagination, scheduler lock, Android release | Complete |
| Hardening | Hardening report | `docs/Hardening-Report.md` |
| Next | Hardening increment | Deferred; see README §2.5 |

---

## 10. Increment 4 Branches and Pull Requests

No pull requests were created: `gh` is unavailable and the browser's GitHub session was not signed in. Branches were pushed and merged locally into `develop` with `--no-ff`, then re-verified before pushing `develop`.

| Branch | Purpose |
| :--- | :--- |
| `feature/weekly-reports` | FR-4.1–4.5 |
| `feature/brevo-reminders` | FR-5.1–5.5 |
| `feature/google-oauth` | FR-1.1 |
| `feature/android-foundation` | Android scaffold, auth, session, dashboard |
| `feature/android-dashboard-time-logs` | Dashboard, OJT setup, time logs |
| `feature/android-journals-ai` | Journals and AI drafts |
| `feature/android-profile-reports` | Profile, reports, PDF sharing |
| `feature/android-google-signin` | Credential Manager Google sign-in |
| `feature/hardening` | CORS, rate limits, transactions, token versions, pagination, scheduler lock, release hardening |
| `fix/android-resume-refresh` | Live-verification fix |
| `fix/android-pdf-download` | Live-verification fix |
| `fix/android-ojt-edit-entry` | Live-verification fix |

Compare URLs use the pattern `https://github.com/Pochyy/InternLog/compare/develop...<branch>`.

## 11. Increment 3 Branches and Pull Requests

| Branch | Purpose | PR |
| :--- | :--- | :--- |
| `feature/increment3-time-logs` | FR-2.1–2.3 | [#1](https://github.com/Pochyy/InternLog/pull/1) |
| `feature/increment3-hours-progress` | FR-2.4–2.5 | [#2](https://github.com/Pochyy/InternLog/pull/2) |
| `feature/increment3-journals` | FR-3.1, 3.2, 3.5 | [#3](https://github.com/Pochyy/InternLog/pull/3) |
| `feature/increment3-ai-polish` | FR-3.3–3.4 | [#4](https://github.com/Pochyy/InternLog/pull/4) |
| `docs/increment3-completion-report` | Regression, screenshots, docs, report | Final release PR |

The integration branch is `Increment-3`; the final release PR is [#6](https://github.com/Pochyy/InternLog/pull/6), merged into `main` and tagged `increment-3-submission`.
