# InternLog: A Smart OJT Journal and Hours Tracking System

**Course:** IT342 — Systems Integration and Architecture 1  
**Deliverable:** Project Development Increment 3 — Daily Hours Tracking, Smart Journal, and AI Journal Polish  
**Repository:** `https://github.com/Pochyy/InternLog.git`

---

## 1. Project Overview

**InternLog** is a web-based On-the-Job Training (OJT), practicum, and internship management system built for the **Registered OJT Student** role.

It replaces unreliable paper logbooks and fragmented notes with one workspace that:

- records daily time in and time out,
- computes rendered hours, remaining hours, completion percentage, and a dynamic completion forecast,
- stores daily work journals with keyword and date-range search,
- turns rough notes into professional journal drafts using the Google Gemini API,
- and preserves all Increment 1 and Increment 2 account, profile, and credential workflows.

The system is intentionally scoped to a single role. Coordinator, supervisor, and approval workflows remain out of scope, consistent with the approved SRS.

---

## 2. Implemented Features

### 2.1 Increment 1 — Authentication, Onboarding, and Dashboard

- Student registration with required-field, email-format, password-length, and confirmation validation.
- Duplicate-email prevention.
- bcrypt password hashing with 10 salt rounds.
- Login, JWT session issuance, and logout with server-side token revocation.
- Role-Based Access Control (`student`) on frontend and backend.
- OJT placement onboarding: host company, required hours, start date, and working days.
- Bento Grid student dashboard with progress, remaining hours, percentage, and completion forecast.

### 2.2 Increment 2 — Profile and Credential Management

- Student profile view and edit for full name, email, Student ID, contact number, academic program, and avatar URL.
- Strict row-level isolation: students cannot read or modify another student's profile.
- Authenticated change password with current-password verification and JWT rotation.
- Forgot/reset password using SHA-256 hashed, 15-minute, single-use recovery tokens.
- Developer recovery notification for local testing when SMTP is not configured.

### 2.3 Increment 3 — Daily Hours, Journal, and AI Polish

#### Daily Time Tracking (`FR-2.1` – `FR-2.3`)

- Time In and Time Out for a selected calendar date.
- Automatic net rendered hours: `(Time Out - Time In) - break minutes`.
- Time Out must be later than Time In on the same date.
- Break minutes are validated and deducted automatically.
- One time log per student per calendar date.
- Duplicate-date requests return `409 Conflict` and direct the student to edit the existing log.
- Only one active in-progress session is allowed across all dates.
- Stale in-progress sessions are visible in history and can be completed or deleted.
- Attendance history with date-range filtering.
- Edit and delete operations with automatic metric recalculation.

#### Hours and Progress (`FR-2.4` – `FR-2.5`)

- Rendered hours are derived from completed time logs, not manually typed.
- Remaining hours and completion percentage are calculated from the student's required hours.
- Estimated completion date uses the student's actual average daily hours and configured working days.
- The OJT profile cache is recalculated after every log mutation.
- Dashboard, profile, and `/auth/me` responses return live metrics.

#### Daily Journal (`FR-3.1`, `FR-3.2`, `FR-3.5`)

- Create, view, edit, and delete one journal entry per training date.
- Raw notes for tasks, tools, and technical learnings.
- Optional skills learned, challenges encountered, and polished journal content.
- Keyword search across raw notes, polished content, skills, and challenges.
- Inclusive date-range filtering.
- Duplicate-date protection.
- Strict row-level isolation.

#### AI Journal Polish (`FR-3.3`, `FR-3.4`)

- Backend-only Google Gemini REST integration.
- “Enhance with AI” produces a draft from the student's raw notes.
- The draft is placed in an editable textarea and is **never auto-saved**.
- The student must review, edit, and click Save before anything is persisted.
- AI-assisted entries are labelled in the journal list.
- Missing-key, timeout, rate-limit, and upstream-failure states degrade gracefully.
- Per-user rate limit: 10 AI requests per 60 seconds.
- Request timeout: 10 seconds.

### 2.4 Deferred / Optional

The following remain planned for a later increment:

- Weekly report compilation and printable PDF export (`FR-4.1` – `FR-4.5`).
- Brevo transactional email reminders (`FR-5.1` – `FR-5.5`).
- Google OAuth 2.0 and the companion Android client.

---

## 3. Technology Stack

| Layer | Technology |
| :--- | :--- |
| Frontend | React 18, Vite, React Router v6, responsive CSS with Bento Grid layout |
| Backend | Node.js, Express.js, RESTful API |
| Database | SQLite via `sql.js`, persisted to `backend/data/internlog.db` |
| Authentication | bcryptjs, JSON Web Tokens, revoked-token blocklist |
| AI | Google Gemini REST API (`gemini-1.5-flash` by default) |
| Testing | Node built-in test runner, Supertest |

---

## 4. Project Structure

```text
InternLog/
├── backend/
│   ├── data/
│   │   └── internlog.db                  # Runtime SQLite database (ignored by git)
│   ├── src/
│   │   ├── config/
│   │   │   └── db.js                     # Schema, migrations, test DB path, demo seed
│   │   ├── controllers/
│   │   │   ├── authController.js         # Registration, login, logout, password flows
│   │   │   ├── userController.js         # Student profile management
│   │   │   ├── profileController.js      # OJT placement and metrics
│   │   │   ├── logController.js          # Time logs, history, summary
│   │   │   └── journalController.js      # Journal CRUD, search, AI polish
│   │   ├── middleware/
│   │   │   └── auth.js                   # JWT authentication and student RBAC
│   │   ├── routes/
│   │   │   ├── authRoutes.js
│   │   │   ├── userRoutes.js
│   │   │   ├── profileRoutes.js
│   │   │   ├── logRoutes.js
│   │   │   └── journalRoutes.js
│   │   ├── services/
│   │   │   ├── metricsService.js         # Hours, percentages, forecast, profile cache
│   │   │   └── geminiService.js          # Gemini REST client, timeout, rate limit
│   │   ├── utils/
│   │   │   ├── dateTime.js               # Asia/Manila date and time helpers
│   │   │   └── validation.js             # Shared validation helpers
│   │   └── server.js                     # Express app, routes, error handling
│   ├── tests/
│   │   ├── dateTime.test.js
│   │   ├── increment3.test.js
│   │   ├── regression.test.js
│   │   └── seed.test.js
│   ├── .env.example
│   └── package.json
├── docs/
│   ├── Increment-2-Completion-Report.pdf
│   ├── Increment-3-Completion-Report.pdf
│   ├── IT342_G01_Lariosa_Vinzent_InternLog_SRS.docx.pdf
│   ├── IT342-PD-Completion-Report-Template.docx
│   ├── RUNNING.md
│   ├── screenshots/increment3/
│   └── superpowers/
│       ├── specs/2026-12-02-increment-3-design.md
│       └── plans/2026-12-02-increment-3-core.md
├── frontend/
│   ├── src/
│   │   ├── components/
│   │   │   ├── Navbar.jsx
│   │   │   ├── OjtSetupModal.jsx
│   │   │   ├── ChangePasswordCard.jsx
│   │   │   └── ProtectedRoute.jsx
│   │   ├── context/AuthContext.jsx
│   │   ├── pages/
│   │   │   ├── Login.jsx
│   │   │   ├── Register.jsx
│   │   │   ├── ForgotPassword.jsx
│   │   │   ├── ResetPassword.jsx
│   │   │   ├── StudentDashboard.jsx
│   │   │   ├── TimeLogs.jsx
│   │   │   ├── Journals.jsx
│   │   │   └── UserProfile.jsx
│   │   ├── api.js
│   │   ├── time.js
│   │   ├── App.jsx
│   │   ├── index.css
│   │   └── main.jsx
│   ├── tests/
│   │   └── time.test.js
│   ├── index.html
│   ├── vite.config.js
│   └── package.json
├── run.ps1
├── README.md
├── PROJECT_SUMMARY.md
└── AI_CONTINUATION.md
```

---

## 5. Setup and Execution

For the short runbook, see [`docs/RUNNING.md`](docs/RUNNING.md). On Windows you can also run `.\run.ps1` from the repository root.

### Prerequisites

- Node.js 18 or newer
- npm 9 or newer

### 5.1 Backend

```bash
cd backend
npm install
```

Create `backend/.env` from `backend/.env.example` and set a local JWT secret:

```env
PORT=5000
JWT_SECRET=replace-with-a-local-secret
JWT_EXPIRES_IN=24h
GEMINI_API_KEY=
GEMINI_MODEL=gemini-1.5-flash
APP_TIMEZONE=Asia/Manila
SEED_DEMO=true
```

Start the API:

```bash
npm start
```

The API runs at `http://localhost:5000`.

### 5.2 Gemini API Key

AI journal polishing requires a **Google AI Studio Gemini API key**.

> **OpenCode Go keys are not Gemini API keys.** OpenCode Go is the provider for the coding agent; the InternLog backend does not read it. Do not put an OpenCode Go key in `GEMINI_API_KEY`.

1. Create a key in Google AI Studio: `https://aistudio.google.com/app/apikey`.
2. Put it in `backend/.env` as `GEMINI_API_KEY=...`.
3. Set `GEMINI_MODEL` to a supported Gemini model if the default is unavailable.
4. Do **not** put the key in the frontend or any `VITE_*` variable.
5. Do **not** commit `backend/.env`; it is ignored by git.

If the key is missing, the rest of the journal feature still works, and the AI endpoint returns a clear “AI polishing is not configured” message. See [`docs/RUNNING.md`](docs/RUNNING.md) for the full key setup and troubleshooting steps.

### 5.3 Frontend

```bash
cd frontend
npm install
npm run dev
```

The frontend runs at `http://localhost:5173`.

### 5.4 Tests

```bash
cd backend
npm test
```

```bash
cd frontend
npm test
npm run build
```

---

## 6. API Endpoints

Base URL: `http://localhost:5000/api`

### Authentication

| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/health` | Public | API health status |
| `POST` | `/auth/register` | Public | Create student account |
| `POST` | `/auth/login` | Public | Authenticate and receive JWT |
| `POST` | `/auth/logout` | Student | Revoke active JWT |
| `GET` | `/auth/me` | Student | Current user and live OJT metrics |
| `PUT` | `/auth/change-password` | Student | Verify current password and rotate JWT |
| `POST` | `/auth/forgot-password` | Public | Create 15-minute single-use recovery token |
| `GET` | `/auth/verify-reset-token` | Public | Validate recovery token |
| `POST` | `/auth/reset-password` | Public | Consume token and save new password |

### Profile and OJT Placement

| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/users/profile` | Student | Own student profile |
| `PUT` | `/users/profile` | Student | Update own student profile |
| `GET` | `/users/:userId` | Student | Own profile only; cross-user access returns `403` |
| `PUT` | `/users/:userId` | Student | Own profile only; cross-user access returns `403` |
| `GET` | `/profile` | Student | OJT placement and live metrics |
| `PUT` | `/profile` | Student | Create or update OJT placement |

### Time Logs

| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/logs?from=&to=` | Student | Own time logs and summary |
| `GET` | `/logs/today` | Student | Today's log and active session |
| `GET` | `/logs/summary` | Student | Rendered, remaining, percentage, forecast |
| `POST` | `/logs/time-in` | Student | Start a time log |
| `PUT` | `/logs/:logId/time-out` | Student | Complete a time log |
| `PUT` | `/logs/:logId` | Student | Edit a time log |
| `DELETE` | `/logs/:logId` | Student | Delete a time log |

### Journals

| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/journals?q=&from=&to=` | Student | Search and filter own journals |
| `POST` | `/journals` | Student | Create a journal entry |
| `GET` | `/journals/:journalId` | Student | Read own journal entry |
| `PUT` | `/journals/:journalId` | Student | Update own journal entry |
| `DELETE` | `/journals/:journalId` | Student | Delete own journal entry |
| `POST` | `/journals/ai-polish` | Student | Return an AI draft; persists nothing |

All protected routes require `Authorization: Bearer <JWT>` and the `student` role.

---

## 7. Business Rules

### Time Logs

- OJT profile must be configured before logging time.
- One log per student per calendar date.
- One active in-progress session across all dates.
- Time Out must be later than Time In.
- Break minutes must be between 0 and 480.
- Net rendered minutes must be greater than zero.
- A single shift may not exceed 16 hours.
- Future dates and dates before the OJT start date are rejected.
- Rendered hours are computed server-side only.

### Journals

- One journal entry per student per date.
- Raw notes: 10–10,000 characters.
- Polished content: up to 15,000 characters.
- Skills and challenges: up to 3,000 characters each.
- Future dates are rejected.
- Keyword search covers raw notes, polished content, skills, and challenges.
- AI output is a draft only and is saved only through the normal journal endpoints.

---

## 8. Security

- bcrypt password hashing (10 rounds).
- JWT authentication with logout revocation.
- `student` role enforcement on every protected route.
- Row-level ownership checks on profiles, logs, and journals.
- Parameterized SQLite queries.
- Backend-only Gemini key; no frontend secret exposure.
- Input validation on dates, times, breaks, text lengths, and auth fields.
- Secret scan performed before commits.
- `backend/.env` and runtime databases are ignored by git.

Known limitation: password changes and resets revoke the current token but do not invalidate every other active session for the same student. A future `token_version` claim can close that gap.

---

## 9. Test Account

The demo student is seeded idempotently when the database is created:

- **Email:** `student.demo@internlog.edu.ph`
- **Password:** `InternLog2026!`
- **Role:** Registered OJT Student (`student`)

The seed also creates 15 completed demo time logs totaling 120 hours and three demo journal entries.

---

## 10. Current Status

| Increment | Feature | Status |
| :--- | :--- | :--- |
| 1 | Registration, login, logout, JWT, RBAC | Complete |
| 1 | OJT placement setup and dashboard | Complete |
| 2 | Student profile management | Complete |
| 2 | Change password | Complete |
| 2 | Forgot/reset password | Complete |
| 3 | Daily time in/time out | Complete |
| 3 | Duplicate prevention and edit/delete | Complete |
| 3 | Hours, progress, and actual-average forecast | Complete |
| 3 | Daily journal CRUD and search | Complete |
| 3 | Gemini AI journal polish with human review | Complete (requires `GEMINI_API_KEY` for live AI) |
| 3 | Completion report | `docs/Increment-3-Completion-Report.pdf` |
| 4 | Weekly report compilation and PDF export | Planned |
| 4 | Brevo email reminders | Planned |
| Final | Google OAuth 2.0 and Android client | Planned |

---

## 11. Increment 3 Branches and Pull Requests

| Branch | Purpose | PR |
| :--- | :--- | :--- |
| `feature/increment3-time-logs` | FR-2.1–2.3: time logs, validation, history UI | [#1](https://github.com/Pochyy/InternLog/pull/1) |
| `feature/increment3-hours-progress` | FR-2.4–2.5: live metrics and actual-average forecast | [#2](https://github.com/Pochyy/InternLog/pull/2) |
| `feature/increment3-journals` | FR-3.1, 3.2, 3.5: journal CRUD/search and UI | [#3](https://github.com/Pochyy/InternLog/pull/3) |
| `feature/increment3-ai-polish` | FR-3.3–3.4: Gemini polish and human-in-the-loop | [#4](https://github.com/Pochyy/InternLog/pull/4) |
| `docs/increment3-completion-report` | Regression, screenshots, documentation, report | Final release PR |

The integration branch is `Increment-3`; the final release PR is [#6](https://github.com/Pochyy/InternLog/pull/6), merged into `main` and tagged `increment-3-submission`.
