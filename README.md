# InternLog: A Smart OJT Journal and Hours Tracking System

**Course:** IT342 — Systems Integration and Architecture 1  
**Deliverable:** Project Hardening — Spring Boot Migration, Resilience, and Release Hardening (Increment 4 features retained)  
**Repository:** `https://github.com/Pochyy/InternLog.git`

---

## 1. Project Overview

**InternLog** is a web and Android On-the-Job Training (OJT), practicum, and internship management system built for the **Registered OJT Student** role. It uses a React 18 frontend and a Spring Boot 3.5 REST API.

It replaces unreliable paper logbooks and fragmented notes with one workspace that:

- records daily time in and time out,
- computes rendered hours, remaining hours, completion percentage, and a dynamic completion forecast,
- stores daily work journals with keyword and date-range search,
- turns rough notes into professional journal drafts using the Google Gemini API,
- compiles editable weekly reports and exports them as real PDFs,
- sends Brevo transactional reminders for unlogged days and pending reports,
- supports Google sign-in on the web and in the Android client,
- and preserves all Increment 1–3 account, profile, log, journal, and credential workflows.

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

### 2.4 Increment 4 — Weekly Reports, Reminders, Google Sign-In, and Android

#### Weekly Reports (`FR-4.1` – `FR-4.5`)

- Monday-based week blocks from the OJT start week through the current week.
- Weekly totals from completed time logs only; journal-only dates still appear as daily rows.
- Editable Gemini executive-summary draft; nothing is persisted until the student saves.
- One saved report per student per week (`UNIQUE (user_id, week_start)`), upsert on save.
- Update endpoint keeps the week immutable and recomputes the week's minutes.
- Real PDF export with student/company metadata, daily table, journal excerpts, and the saved summary.
- Row-level isolation: another student's report returns `404`.

#### Brevo Reminders (`FR-5.1` – `FR-5.5`)

- Evening unlogged-day reminder for configured working days that still have no completed log.
- End-of-week pending weekly report reminder for weeks with entries but no saved report.
- `notification_logs` uniqueness prevents duplicate sends; failed attempts retry.
- Scheduler checks every 15 minutes, runs once per local date at `REMINDER_HOUR`, and is disabled unless `ENABLE_REMINDERS=true`.
- Manual, self-scoped trigger `POST /api/reminders/run`; no user id, date, or type in the body.
- Provider failures never throw or abort the reminder loop.

#### Google Sign-In (`FR-1.1`)

- Web authorization-code flow with a signed 10-minute state and server-side code exchange.
- Android ID-token flow that accepts the Android and web client audiences.
- Existing verified emails link once to a Google account; conflicting links return `409`.
- Google-only accounts store an unusable random password hash, so password login always fails.
- Public callback page verifies state and surfaces cancelled/denied/missing-code states.

#### Android Client (`android/`)

- Kotlin 2.2.21 + Jetpack Compose; package `com.internlog.app`; minSdk 26, targetSdk 36.
- Email/password auth, dashboard with progress/forecast, OJT setup/edit, time logs with history edit/delete, journals with editable AI draft, profile + password rotation, weekly reports with PDF share.
- Retrofit/OkHttp networking, DataStore session, automatic 401 sign-out, and debug-only path/status logging.
- Native Google Sign-In uses Credential Manager with the public **web** client as `serverClientId` and the Android client for package/SHA-1 authorization. Live-verified on a physical Galaxy S23 Ultra (Android 16, Play Services) with account reuse and password-login rejection.

### 2.5 Project Hardening (completed)

- **Spring Boot migration:** the Express/sql.js API was replaced with Spring Boot 3.5.16, Spring Security, Spring Data JPA, H2, Bean Validation, and a global exception handler.
- **Consistent API envelope:** every endpoint returns `{success, message, data}`; validation and controlled failures use the same shape.
- **Spring Security JWT:** a stateless filter validates the token, revoked-token blocklist, expiry, and `token_version`; `/api/**` is authenticated and role-checked.
- **CORS allowlist:** `CORS_ORIGINS` controls browser origins; disallowed origins are rejected without an `Access-Control-Allow-Origin` header.
- **Pagination:** `/logs`, `/journals`, and `/reports/weeks` accept `page`/`limit` and return pagination metadata; the web and Android lists load more on demand.
- **Transactional writes:** auth changes/resets, profile upserts, log writes, journal writes, and weekly report saves are atomic.
- **Token-version revocation:** password changes/resets bump `token_version`, invalidating every older session; expired revoked tokens are pruned on startup and every six hours.
- **Scheduler locking:** an atomic database lock prevents duplicate reminder batches; the scheduler remains disabled unless `ENABLE_REMINDERS=true`.
- **Frontend resilience:** unknown routes render a 404 page; authenticated 401 responses clear the token and redirect to login.
- **Android release hardening:** release builds can be signed from an ignored `android/keystore.properties`; the release manifest disables cleartext traffic and uses a system-only trust config.
- **Automated tests:** 17 backend JUnit/MockMvc tests, 3 frontend tests, and 16 JVM + 16 instrumented Android tests.

See [`docs/Hardening-Report.md`](docs/Hardening-Report.md) and `docs/InternLog-Lariosa-Vinzent-G01-Hardening.pdf` for implementation and verification evidence.

---

## 3. Technology Stack

| Layer | Technology |
| :--- | :--- |
| Frontend | React 18, Vite, React Router v6, responsive CSS with Bento Grid layout |
| Backend | Spring Boot 3.5.16, Spring MVC, RESTful JSON API, Java 17 |
| Persistence | Spring Data JPA, Hibernate, H2 file database (`backend/data/internlog.*`) |
| Security | Spring Security, BCrypt, stateless JWT filter, revoked-token blocklist, `token_version` |
| Validation | Jakarta Bean Validation plus service-level business rules |
| AI | Google Gemini REST API (`gemini-3.5-flash-lite` by default) |
| Email | Brevo transactional email API (backend only) |
| PDF | Apache PDFBox A4 rendering |
| Android | Kotlin 2.2.21, Jetpack Compose (BOM 2026.01.00), Retrofit, OkHttp, DataStore |
| Testing | JUnit 5, Spring Boot Test, MockMvc, MockWebServer, Node test runner, Compose UI tests |

---

## 4. Project Structure

```text
InternLog/
├── backend/
│   ├── src/main/java/com/internlog/
│   │   ├── common/                     # ApiResponse, exceptions, date/page/text helpers
│   │   ├── config/                     # AppProperties, JWT filter/service, CORS, rate limits
│   │   ├── controller/                 # Auth, user, profile, logs, journals, reports, reminders
│   │   ├── domain/                     # JPA entities and constraints
│   │   ├── dto/Dtos.java               # Request/response records
│   │   ├── repo/                       # Spring Data repositories
│   │   └── service/                    # Auth, metrics, logs, journals, reports, PDF, Gemini, Brevo, Google
│   ├── src/main/resources/application.yml
│   ├── src/test/java/com/internlog/    # 17 JUnit/MockMvc tests
│   ├── src/test/resources/application-test.yml
│   ├── data/                           # Runtime H2 files (ignored by git)
│   ├── .env.example
│   ├── pom.xml
│   └── mvnw, mvnw.cmd                  # Maven wrapper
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
│   │   │   ├── Reports.jsx
│   │   │   ├── GoogleCallback.jsx
│   │   │   ├── NotFound.jsx               # 404 page for unknown routes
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
├── android/
│   ├── app/src/main/java/com/internlog/app/
│   │   ├── data/                         # Retrofit API, session, repositories
│   │   └── ui/                           # Auth, dashboard, setup, logs, journals, profile, reports
│   ├── app/src/test/                     # JVM repository/API tests
│   ├── app/src/androidTest/              # Compose UI tests
│   ├── local.properties.example
│   └── gradlew.bat
├── run.ps1
├── README.md
├── PROJECT_SUMMARY.md
└── AI_CONTINUATION.md
```

---

## 5. Setup and Execution

For the short runbook, see [`docs/RUNNING.md`](docs/RUNNING.md). On Windows you can also run `.\run.ps1` from the repository root.

### Prerequisites

- Java 17 (JDK) for the Spring Boot backend; the Maven wrapper is included.
- Node.js 18 or newer and npm 9 or newer for the React frontend.
- Android Studio with SDK 36 only if you are building the Android client.

### 5.1 Backend

```bash
cd backend
```

Create `backend/.env` from `backend/.env.example` and set a local JWT secret:

```env
PORT=5000
JWT_SECRET=replace-with-a-local-secret
JWT_EXPIRES_HOURS=24
APP_TIMEZONE=Asia/Manila
SEED_DEMO=true

DB_URL=jdbc:h2:file:./data/internlog;AUTO_SERVER=TRUE
DB_USERNAME=sa
DB_PASSWORD=
JPA_DDL_AUTO=update

GEMINI_API_KEY=
GEMINI_MODEL=gemini-3.5-flash-lite

BREVO_API_KEY=
BREVO_SENDER_EMAIL=
BREVO_SENDER_NAME=InternLog
BREVO_API_BASE_URL=https://api.brevo.com/v3
APP_BASE_URL=http://localhost:5173
ENABLE_REMINDERS=false
REMINDER_HOUR=18
REMINDER_WEEKLY_DAY=Friday

GOOGLE_CLIENT_ID=
GOOGLE_CLIENT_SECRET=
GOOGLE_REDIRECT_URI=http://localhost:5173/auth/google/callback
GOOGLE_ANDROID_CLIENT_ID=

CORS_ORIGINS=http://localhost:5173,http://127.0.0.1:5173
GLOBAL_RATE_LIMIT_MAX=1200
AUTH_RATE_LIMIT_MAX=100
```

`backend/.env.example` contains placeholders only. `backend/.env`, `frontend/.env.local`, and `android/local.properties` are ignored local files and must never be committed.

Start the API:

```bash
# Windows
.\mvnw.cmd spring-boot:run

# macOS / Linux
./mvnw spring-boot:run
```

The API runs at `http://localhost:5000`. The H2 database is created under `backend/data/`; `JPA_DDL_AUTO=update` keeps the local schema current. The demo seed runs only when `SEED_DEMO` is not `false`.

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
# Windows
.\mvnw.cmd test
# macOS / Linux
./mvnw test
```

Current backend suite: **17 tests passing** (JUnit 5 + Spring Boot Test + MockMvc + MockWebServer): auth and security, CORS allowlist, logs, journals, weekly reports/PDF, reminder failure handling, Google success/failure, and Gemini failure. Tests use an in-memory H2 database and mocked external HTTP; no live API key is required.

```bash
cd frontend
npm test
npm run build
```

Frontend: **3 timezone tests passing** and a successful Vite production build.

```powershell
cd android
.\gradlew.bat assembleDebug
.\gradlew.bat test
.\gradlew.bat connectedAndroidTest
```

Android: **16 JVM tests** and **16 instrumented Compose tests** passing (physical Galaxy S23 Ultra and API 36 AVD).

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
| `GET` | `/auth/google/url` | Public | Google consent URL plus signed state |
| `POST` | `/auth/google` | Public | Complete web code or Android ID-token sign-in |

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

### Weekly Reports

| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/reports/weeks` | Student | All OJT weeks with totals and saved state |
| `GET` | `/reports/weekly?week_start=` | Student | Daily rows, journal excerpts, saved report |
| `POST` | `/reports/weekly/summarize` | Student | Gemini summary draft; persists nothing |
| `POST` | `/reports/weekly` | Student | Create or upsert the week's saved report |
| `PUT` | `/reports/weekly/:reportId` | Student | Update the summary; week is immutable |
| `GET` | `/reports/weekly/:reportId/pdf` | Student | Real A4 PDF download |

### Reminders

| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/reminders/run` | Student | Self-scoped reminder check (no body input) |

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

- Spring Security with a stateless JWT filter; BCrypt password hashing.
- JWT logout revocation and a `token_version` claim that invalidates every older session after a password change or reset.
- Revoked-token rows carry their JWT expiry and are pruned periodically.
- CORS restricted to configured browser origins; per-IP rate limits on the API and auth routes.
- `student` role enforcement on every protected route.
- Row-level ownership checks on profiles, logs, and journals.
- Spring Data JPA parameter binding for all queries; Bean Validation on request DTOs.
- Backend-only Gemini key; no frontend secret exposure.
- Input validation on dates, times, breaks, text lengths, and auth fields.
- Secret scan performed before commits.
- `backend/.env`, runtime H2 files, and Android signing material are ignored by git.

Residual risk: the H2 file database and the in-process rate-limit store make this a single-API-instance deployment. The database scheduler lock prevents duplicate reminder batches, but a multi-instance production deployment should move to a shared database and distributed rate limiting.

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
| 4 | Weekly report compilation and editable AI summary | Complete |
| 4 | Saved weekly report and real PDF export | Complete |
| 4 | Brevo unlogged-day and pending-report reminders | Complete; `ENABLE_REMINDERS=false` locally |
| 4 | Google OAuth 2.0 web sign-in | Complete; live check blocked by Google's sign-in prompt |
| 4 | Android student-workflow client | Complete (email/password) |
| 4 | Android Google Sign-In | Complete; live-verified on a physical device |
| 4 | Increment 4 status report | `docs/Remaining-Features-Report.md` |
| Hardening | Spring Boot 3.5 migration with Spring Security, JPA/H2, and Bean Validation | Complete |
| Hardening | 17 backend tests, CORS allowlist, transactions, pagination, token versions, scheduler lock | Complete |
| Hardening | Frontend Not Found route and expired-session redirect | Complete |
| Hardening | Android release hardening and API compatibility | Complete |
| Hardening | Hardening report | `docs/Hardening-Report.md` and `docs/InternLog-Lariosa-Vinzent-G01-Hardening.pdf` |

---

## 11. Branch and Pull Request History

### 11.1 Project Hardening (Increment 5)

| Branch | Purpose | PR |
| :--- | :--- | :--- |
| `hardening/spring-boot-foundation` | Spring Boot migration, Spring Security, JPA/H2, validation, 16 backend tests | [#7](https://github.com/Pochyy/InternLog/pull/7) |
| `hardening/frontend-resilience` | 404 route and 401 expired-session redirect | [#8](https://github.com/Pochyy/InternLog/pull/8) |
| `test/core-feature-tests` | Google success-path integration test and hardening documentation | [#9](https://github.com/Pochyy/InternLog/pull/9) |
| `release/increment-5` | `develop` → `main` release | [#10](https://github.com/Pochyy/InternLog/pull/10) |

The hardening branches targeted `develop`; release PR #10 promoted the verified history into `main`.

### 11.2 Increment 4 (historical)

`gh` was not installed during Increment 4 and the browser's GitHub session was not signed in, so those branches were merged locally into `develop` with `--no-ff` and re-verified before `develop` was pushed.

| Branch | Purpose | Compare URL |
| :--- | :--- | :--- |
| `feature/weekly-reports` | FR-4.1–4.5: weeks, AI summary, save, PDF | `https://github.com/Pochyy/InternLog/compare/develop...feature/weekly-reports` |
| `feature/brevo-reminders` | FR-5.1–5.5: Brevo reminders, logs, scheduler | `https://github.com/Pochyy/InternLog/compare/develop...feature/brevo-reminders` |
| `feature/google-oauth` | FR-1.1: web and Android Google sign-in | `https://github.com/Pochyy/InternLog/compare/develop...feature/google-oauth` |
| `feature/android-foundation` | Gradle project, auth, session, dashboard | `https://github.com/Pochyy/InternLog/compare/develop...feature/android-foundation` |
| `feature/android-dashboard-time-logs` | Dashboard, OJT setup, time logs | `https://github.com/Pochyy/InternLog/compare/develop...feature/android-dashboard-time-logs` |
| `feature/android-journals-ai` | Journals and AI polish drafts | `https://github.com/Pochyy/InternLog/compare/develop...feature/android-journals-ai` |
| `feature/android-profile-reports` | Profile, reports, PDF sharing | `https://github.com/Pochyy/InternLog/compare/develop...feature/android-profile-reports` |
| `feature/android-google-signin` | Credential Manager Google sign-in | `https://github.com/Pochyy/InternLog/compare/develop...feature/android-google-signin` |
| `fix/android-resume-refresh` | Reload lists whenever a screen resumes | `https://github.com/Pochyy/InternLog/compare/develop...fix/android-resume-refresh` |
| `fix/android-pdf-download` | Read streamed PDFs off the main thread | `https://github.com/Pochyy/InternLog/compare/develop...fix/android-pdf-download` |
| `fix/android-ojt-edit-entry` | Reachable OJT setup edit entry | `https://github.com/Pochyy/InternLog/compare/develop...fix/android-ojt-edit-entry` |
| `feature/hardening` | CORS, rate limits, transactions, token versions, pagination, scheduler lock, release hardening | `https://github.com/Pochyy/InternLog/compare/develop...feature/hardening` |

`main` contains all Increment 4 and hardening work and is tagged `increment-4-submission`; `develop` is synced with `main`.

## 12. Increment 3 Branches and Pull Requests

| Branch | Purpose | PR |
| :--- | :--- | :--- |
| `feature/increment3-time-logs` | FR-2.1–2.3: time logs, validation, history UI | [#1](https://github.com/Pochyy/InternLog/pull/1) |
| `feature/increment3-hours-progress` | FR-2.4–2.5: live metrics and actual-average forecast | [#2](https://github.com/Pochyy/InternLog/pull/2) |
| `feature/increment3-journals` | FR-3.1, 3.2, 3.5: journal CRUD/search and UI | [#3](https://github.com/Pochyy/InternLog/pull/3) |
| `feature/increment3-ai-polish` | FR-3.3–3.4: Gemini polish and human-in-the-loop | [#4](https://github.com/Pochyy/InternLog/pull/4) |
| `docs/increment3-completion-report` | Regression, screenshots, documentation, report | Final release PR |

The integration branch is `Increment-3`; the final release PR is [#6](https://github.com/Pochyy/InternLog/pull/6), merged into `main` and tagged `increment-3-submission`.
