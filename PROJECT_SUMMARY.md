# InternLog: Project Summary & Technical Documentation

**Repository:** `https://github.com/Pochyy/InternLog.git`  
**Course:** IT342 — Systems Integration and Architecture 1  
**Project Name:** InternLog: A Smart OJT Journal and Hours Tracking System  
**Current Milestone:** Project Development Increment 3 — Daily Hours Tracking, Smart Journal, and AI Journal Polish  
**Last Updated:** December 2, 2026

---

## 1. Executive Summary

**InternLog** is a web-based On-the-Job Training (OJT), practicum, and internship management platform for the **Registered OJT Student** role.

The system replaces paper logbooks and fragmented notes with:

- daily time in/time out logging,
- automatic rendered-hours computation,
- live progress and completion forecasting,
- daily journal CRUD with keyword/date search,
- and Gemini-assisted journal polishing with mandatory human review.

Increment 3 extends the completed Increment 1 authentication/dashboard foundation and Increment 2 profile/credential workflows without changing the single-role scope defined by the approved SRS.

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
React 18 SPA (Vite)
  ├── Auth, profile, and OJT setup
  ├── Time Logs workspace
  ├── Journal workspace with AI draft review
  └── Bento Grid dashboard

HTTP / REST API (JSON)
Authorization: Bearer <JWT>

Express.js API
  ├── authenticateToken + requireRole('student')
  ├── authController / userController / profileController
  ├── logController
  ├── journalController
  ├── metricsService
  └── geminiService

SQLite via sql.js
  ├── users
  ├── ojt_profiles
  ├── revoked_tokens
  ├── password_reset_tokens
  ├── daily_time_logs
  └── journal_entries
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
| AI | Google Gemini REST API | Journal polishing |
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
  last_login_at TEXT
);
```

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
  revoked_at TEXT NOT NULL
);
```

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

### 3.7 ERD

```mermaid
erDiagram
    users ||--o| ojt_profiles : "configures"
    users ||--o{ revoked_tokens : "revokes on logout"
    users ||--o{ password_reset_tokens : "requests recovery"
    users ||--o{ daily_time_logs : "records"
    users ||--o{ journal_entries : "writes"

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
| `GET` | `/logs?from=&to=` | Own logs and all-time summary |
| `GET` | `/logs/today` | Today's log and active-session state |
| `GET` | `/logs/summary` | Live metrics and active session |
| `POST` | `/logs/time-in` | Create an in-progress log |
| `PUT` | `/logs/:logId/time-out` | Complete a log |
| `PUT` | `/logs/:logId` | Edit a log and recompute |
| `DELETE` | `/logs/:logId` | Delete a log and recompute |

### 4.4 Journals

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/journals?q=&from=&to=` | Search and filter own journals |
| `POST` | `/journals` | Create a journal entry |
| `GET` | `/journals/:journalId` | Read own journal |
| `PUT` | `/journals/:journalId` | Update own journal |
| `DELETE` | `/journals/:journalId` | Delete own journal |
| `POST` | `/journals/ai-polish` | Return an editable Gemini draft; no persistence |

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
- `/profile` — protected student route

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
- Parameterized SQL queries.
- Server-side computed rendered minutes; clients cannot submit hours.
- Date, time, break, text-length, and future-date validation.
- Backend-only Gemini key.
- Rate limiting on AI requests.
- Secret scan before commits.
- Runtime database and `.env` ignored by git.

Known limitation: password reset/change revokes the current token but not every other active session. A future `token_version` claim is recommended.

---

## 8. Testing

### Automated

- `backend/tests/dateTime.test.js` — Asia/Manila date and time utilities.
- `backend/tests/increment3.test.js` — time logs, metrics, journals, AI endpoint, authorization.
- `backend/tests/regression.test.js` — Increments 1 and 2 regression coverage.

Current suite: **44 tests passing**. The frontend timezone helper has 3 additional tests.

### Browser Verification

- Login and dashboard.
- OJT setup modal.
- Time in, time out, edit, delete, duplicate-date error, invalid time-out error.
- Journal create, edit, delete, duplicate-date error, keyword search, date filter.
- AI draft review, editable output, no persistence before Save, saved AI-assisted badge.
- Profile view/edit regression.
- Responsive checks at 360 px and desktop widths.
- Console checks with only expected HTTP validation errors.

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
| 4 | Weekly report compilation and PDF export | Planned |
| 4 | Brevo email reminders | Planned |
| Final | Google OAuth 2.0 and Android client | Planned |

---

## 10. Increment 3 Branches and Pull Requests

| Branch | Purpose | PR |
| :--- | :--- | :--- |
| `feature/increment3-time-logs` | FR-2.1–2.3 | [#1](https://github.com/Pochyy/InternLog/pull/1) |
| `feature/increment3-hours-progress` | FR-2.4–2.5 | [#2](https://github.com/Pochyy/InternLog/pull/2) |
| `feature/increment3-journals` | FR-3.1, 3.2, 3.5 | [#3](https://github.com/Pochyy/InternLog/pull/3) |
| `feature/increment3-ai-polish` | FR-3.3–3.4 | [#4](https://github.com/Pochyy/InternLog/pull/4) |
| `docs/increment3-completion-report` | Regression, screenshots, docs, report | Final release PR |

The integration branch is `Increment-3`; the final release PR is [#6](https://github.com/Pochyy/InternLog/pull/6). The `increment-3-submission` tag is created when the report is merged into `main`.
