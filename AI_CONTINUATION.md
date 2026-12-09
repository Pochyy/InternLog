# AI Continuation & Repository Handoff Guide

> **MANDATORY INSTRUCTION FOR ALL AI ASSISTANTS:**  
> Whenever you start or continue work in this repository, you **MUST** read this file first.  
> For **every change or task you perform in any session**, you **MUST update this file** under the **Session Changelog** and **Active State** sections before concluding your response. This ensures continuous, uninterrupted knowledge transfer across sessions.

---

## 1. Project Identity & Context

* **Project Title:** InternLog: A Smart OJT Journal and Hours Tracking System
* **Course:** IT342 — Systems Integration and Architecture 1
* **Repository:** `https://github.com/Pochyy/InternLog.git`
* **Local Workspace Root:** `C:\Code Files\IT342 - G01\Project`
* **Scope Baseline:** Approved InternLog Software Requirements Specification (SRS).
* **Single Primary Role Invariant:** Scoped exclusively around the **Registered OJT Student (`student`)** role (SRS Sections 1.5, 1.6, 2.2). Do not introduce admin, faculty, or supervisor login portals unless an explicit SRS amendment is provided by the user.

---

## 2. Session Changelog & Ledger

### Session 1: Initial Repository Clone, Audit & Technical Documentation
* **Timestamp:** 2026-11-24
* **Actions Taken:**
  1. Cloned remote GitHub repository (`https://github.com/Pochyy/InternLog.git`) directly into workspace root.
  2. Conducted full codebase audit across backend (`Node.js`/`Express`/`sql.js`) and frontend (`React 18`/`Vite`/`React Router v6`).
  3. Authored [`PROJECT_SUMMARY.md`](file:///c:/Code%20Files/IT342%20-%20G01/Project/PROJECT_SUMMARY.md) containing comprehensive architectural specifications, ERD, endpoint contracts, frontend Bento grid breakdown, and roadmap.
  4. Created [`AI_CONTINUATION.md`](file:///c:/Code%20Files/IT342%20-%20G01/Project/AI_CONTINUATION.md) to serve as persistent context handoff for future AI sessions.
* **Current Git Commit:** `14edbce0d4e6dbc3031bcf38a32601812bde697e`.

### Session 2: Increment 2 Requirements Review & SRS / Completion Report Analysis
* **Timestamp:** 2026-11-25
* **Actions Taken:**
  1. Located and extracted requirements from reference documents in parent directory:
     - `IT342_G01_Lariosa_Vinzent_InternLog_SRS.docx.pdf` (Approved SRS by Vinzent Emmanuel M. Lariosa, IT342 - G01).
     - `IT342-PD-Completion-Report-Template.docx` (Official Increment Completion Report Template).
  2. Analyzed Increment 2 functional requirements:
     - **Feature 1: User Profile Management** (View & edit profile details, avatar, student metadata, input validation, strict user isolation).
     - **Feature 2: Reset Password (Forgot Password)** (Login page entry, expiring single-use token table, password hashing, old session invalidation).
     - **Feature 3: Change Password** (Authenticated modal/view, current password verification via bcrypt, new password validation & confirmation).
  3. Confirmed architectural & operational specifications with user:
     - **Git Branching Strategy:** Separate feature branches (`feature/user-profile-management`, `feature/change-password`, `feature/reset-password`) pushed to remote per feature, then merged into `main` after all features are validated.
     - **Password Reset Token Delivery:** Render a prominent, friendly developer notification banner on screen (with copyable token/direct reset link) plus backend console logging for instant zero-dependency testing.
     - **User Schema Extensions:** Extend `users` table with `student_id_number`, `contact_number`, and `academic_program` alongside existing profile fields.
  4. Prepared step-by-step incremental development, testing, and Git commit/push protocol.
  5. Established requirements for generating `docs/Increment-2-Completion-Report.pdf` from the official report template.
* **Active Status:** Increment 2 100% Complete, tested, merged into `main`, documented in `docs/Increment-2-Completion-Report.pdf`, and pushed to GitHub (`origin/main` + feature branches). Ready for Increment 3 (Daily Time Logging & Smart AI Journal).

### Session 3: Increment 2 Execution — Feature-by-Feature Build, Verification, Report & Final Push
* **Timestamp:** 2026-11-25
* **Feature 1 (`feature/user-profile-management`) — Completed, Verified & Pushed (`8a63414` -> merged `470cf95`):**
  - Extended `users` SQLite schema (`student_id_number`, `contact_number`, `academic_program`, `updated_at`) with automatic non-destructive `ALTER TABLE` migration in `backend/src/config/db.js`.
  - Created `backend/src/controllers/userController.js` and `backend/src/routes/userRoutes.js` (`/api/users/profile` & `/api/users/:userId`) enforcing strict row-level authorization (`403 Forbidden` on cross-user access), format validation, and duplicate email/student ID checks (`409 Conflict`).
  - Built `frontend/src/pages/UserProfile.jsx` in Pro Max Bento Grid layout with View/Edit modes, updated `Navbar.jsx`, `StudentDashboard.jsx`, and `AuthContext.jsx`.
* **Feature 2 (`feature/change-password`) — Completed, Verified & Pushed (`a1a05ea` -> merged `775bea9`):**
  - Implemented `PUT / POST /api/auth/change-password` in `authController.js` verifying `current_password` via `bcrypt.compare`, enforcing length/confirmation/non-reuse rules, hashing `new_password` with 10 salt rounds, revoking prior JWT, and rotating session token.
  - Built `frontend/src/components/ChangePasswordCard.jsx` and integrated it into `UserProfile.jsx` and `AuthContext.jsx`.
* **Feature 3 (`feature/reset-password`) — Completed, Verified & Pushed (`a4508b9` -> merged `8e1bbac`):**
  - Added `password_reset_tokens` table in SQLite storing SHA-256 `token_hash`, 15-minute `expires_at`, and `used_at` single-use timestamp.
  - Implemented `POST /api/auth/forgot-password`, `GET /api/auth/verify-reset-token`, and `POST /api/auth/reset-password`.
  - Built Split-Screen `ForgotPassword.jsx` (with Developer Recovery Notification Banner & copyable token/direct reset button) and `ResetPassword.jsx`, plus added `"Forgot Password?"` link on `Login.jsx`.
* **Main Integration, Hardening & Completion Report:**
  - Added RFC 7519 `jwtid` (`jti`) claims to all signed JWTs (`424dbec`) so sub-second token rotations always generate distinct tokens.
  - Added idempotent default test student seeder (`student.demo@internlog.edu.ph` / `InternLog2026!`) in `backend/src/config/db.js`.
  - Captured 10 live browser screenshots via Playwright and compiled `docs/Increment-2-Completion-Report.pdf` matching the official IT342 PD2 report template.
  - Updated `README.md`, `PROJECT_SUMMARY.md`, and `AI_CONTINUATION.md`, then committed and pushed `main` to `origin/main`.

### Session 4: Increment 3 Execution — Time Logs, Live Metrics, Journals, AI Polish, and Report
* **Timestamp:** 2026-12-02
* **Branches and Pull Requests:**
  * `feature/increment3-time-logs` → PR [#1](https://github.com/Pochyy/InternLog/pull/1)
  * `feature/increment3-hours-progress` → PR [#2](https://github.com/Pochyy/InternLog/pull/2)
  * `feature/increment3-journals` → PR [#3](https://github.com/Pochyy/InternLog/pull/3)
  * `feature/increment3-ai-polish` → PR [#4](https://github.com/Pochyy/InternLog/pull/4)
  * `docs/increment3-completion-report` → final documentation/report branch
  * Integration branch: `Increment-3`; release PR [#6](https://github.com/Pochyy/InternLog/pull/6) merged into `main`. The `increment-3-submission` tag marks the final release.
* **Backend changes:**
  * Added `daily_time_logs` and `journal_entries` tables with indexes and per-user/date uniqueness.
  * Added `logController` and `logRoutes`: time in, time out, history, edit, delete, summary, today, active-session rules, duplicate-date prevention, and server-side rendered minutes.
  * Added `metricsService`: live rendered/remaining/percentage metrics, actual-average completion forecast, and OJT profile cache recalculation.
  * Added `journalController` and `journalRoutes`: journal CRUD, date/keyword search, duplicate prevention, and row-level isolation.
  * Added `geminiService`: backend-only Gemini REST integration, 10-second timeout, 10-requests/minute per-user rate limit, graceful missing-key/upstream failure handling.
  * Added `backend/tests/dateTime.test.js`, `increment3.test.js`, and `regression.test.js` using Node's test runner and Supertest.
* **Frontend changes:**
  * Added `/time-logs` workspace with clock in/out, active timer, summary cards, history, filters, edit modal, delete confirmation, setup-required state, and stale-session warning.
  * Added `/journals` workspace with journal CRUD, keyword/date filters, editor, AI draft button, editable draft textarea, AI-review badge, and AI-assisted saved state.
  * Updated `StudentDashboard` with live metrics, today's attendance card, active module links, and actual-average forecast copy.
  * Updated `Navbar` and `App` routes for Time Logs and Journal.
  * Added responsive CSS for the new workspaces and a 360 px navigation/layout fix.
* **Verification:**
  * Backend suite: 44 tests passing. Frontend timezone helper: 3 tests passing.
  * Frontend production build: passing.
  * Browser verification: time in/out, edit/delete, duplicate-date error, invalid time-out error, journal CRUD/search/date filter, AI draft review (mock Gemini), saved AI-assisted entry, profile regression, and 360 px checks.
  * Screenshots: `docs/screenshots/increment3/`.
* **Documentation:**
  * Added `docs/superpowers/specs/2026-12-02-increment-3-design.md`.
  * Added `docs/superpowers/plans/2026-12-02-increment-3-core.md`.
  * Added `docs/Increment-3-Completion-Report.pdf`.
  * Updated `README.md`, `PROJECT_SUMMARY.md`, and this handoff file.
* **Known limitation:** Live AI verification requires a Google AI Studio `GEMINI_API_KEY` in `backend/.env`. The AI UI flow was verified against a Gemini-compatible local mock; the production integration is implemented and covered by backend tests. Do not commit the key.

### Session 5: Runbook and One-Command Launcher
* **Timestamp:** 2026-12-02
* Added `docs/RUNNING.md` with manual startup, the Windows launcher, environment configuration, test commands, demo account, and troubleshooting.
* Added `run.ps1` to install missing dependencies, create `backend/.env` from `.env.example` if needed, and start both servers in separate PowerShell windows.
* Clarified that InternLog's AI requires a **Google AI Studio Gemini API key**, not an OpenCode Go key.
* Updated `README.md` with the runbook link, launcher instructions, test commands, and the AI-key distinction.
* Verified `run.ps1` starts both the API and frontend successfully.

---

### Session 6: Increment 4 Execution — Weekly Reports, Reminders, Google OAuth, and Android
* **Timestamp:** 2026-12-06
* **Branches (pushed; no PRs created because `gh` is absent and GitHub was not signed in):**
  * `feature/weekly-reports` → merged into `develop`
  * `feature/brevo-reminders` → merged into `develop`
  * `feature/google-oauth` → merged into `develop`
  * `feature/android-foundation` → merged into `develop`
  * `feature/android-dashboard-time-logs` → merged into `develop`
  * `feature/android-journals-ai` → merged into `develop`
  * `feature/android-profile-reports` → merged into `develop`
  * `fix/android-resume-refresh`, `fix/android-pdf-download`, `fix/android-ojt-edit-entry` → live-verification fixes merged into `develop`
  * `main` was not changed during this session; it was merged and tagged in Session 9.
* **Backend additions:**
  * `weekly_reports` table and index; `reportRoutes`/`reportController`; `reportService` (Monday week blocks, completed-log totals, journal rows, upsert, immutable week on update); `pdfService` (A4 PDF via PDFKit, ASCII-safe text, page numbers); `geminiService` refactored into shared `callGemini` plus weekly summary prompt; default model now `gemini-3.5-flash-lite`; CORS exposes `Content-Disposition`.
  * `notification_logs` table and index; `emailService` (Brevo HTTP client, 10s timeout, controlled errors); `reminderService` (unlogged-day and pending weekly report checks, dedupe/retry, 15-minute scheduler gated by `ENABLE_REMINDERS`); `reminderRoutes`/`reminderController` self-scoped manual trigger.
  * Google identity migration (`users.google_id` + partial unique index); `googleAuthService` (signed 10-minute state, authorization-code exchange, tokeninfo verification, web + Android audiences); `GET /auth/google/url`, `POST /auth/google`; one-time verified-email linking; Google-only accounts use an unusable random password hash.
  * Tests: `reports.test.js`, `reminders.test.js`, `googleAuth.test.js`. Backend suite was 72 tests at the end of this session (80 after hardening).
* **Web additions:**
  * `/reports` page with week selector, daily table, journal excerpts, editable summary, AI draft notice, save/update, and PDF download via `downloadFile`; navbar pill and protected route.
  * Google callback page, `loginWithGoogle` in `AuthContext`, `Continue with Google` on Login/Register, `.env.local` carries only the public `VITE_GOOGLE_CLIENT_ID`.
* **Android additions (`android/`, package `com.internlog.app`):**
  * Gradle 8.14.3 wrapper, AGP 8.13.2, Kotlin 2.2.21, Compose BOM 2026.01.00, minSdk 26, target/compileSdk 36, JDK 17.
  * Retrofit/OkHttp + kotlinx-serialization, `ApiEnvelope`, exact DTOs, interceptors, DataStore session, `UnauthorizedInterceptor` auto-logout, debug-only path/status logging, repositories returning `Result`, `safeApiCall`/`safeBinaryCall`.
  * Screens: login, register, forgot/reset password, dashboard, OJT setup/edit, time logs (in/out, history edit/delete), journals (search/date filters, editor, editable AI draft), profile (edit, change password, logout), reports list/detail (AI summary, save, PDF share via FileProvider).
  * Tests: 15 JVM tests (auth/API/log/journal/report repositories) and 15 instrumented Compose tests.
* **Live verification:**
  * Exactly one live Gemini weekly-summary call: success, `gemini-3.5-flash-lite`, 534-character draft, unpersisted.
  * Exactly one live Brevo send: HTTP 201 with provider message id.
  * Web reports: totals, summary save, real PDF download (`%PDF`, 3.1 KB), 360 px layout checks, no console errors.
  * Google web: consent URL and callback error states verified; live login could not complete because the automation browser had no Google session.
  * Android on API 36 AVD `yt2mp3`: full workflow verified against the local backend; AI verified through a local Gemini-compatible mock on port 5999; PDF filename and `%PDF` bytes verified; no app crashes in the crash buffer.
  * Only one emulator image (`android-36/default`) is installed, so one OS configuration was run.
* **Deferred:** all hardening items in README §2.5 (CORS, sql.js transactions, pagination, token versioning, general rate limiting, Android release hardening, scheduler locking). Android Google Sign-In was completed and live-verified in Session 7.

### Session 7: Android Google Sign-In — Implementation and Live Phone Verification
* **Timestamp:** 2026-12-07
* **Implementation:**
  * Added `androidx.credentials:credentials:1.5.0`, `credentials-play-services-auth:1.5.0`, and `com.google.android.libraries.identity.googleid:googleid:1.1.1`.
  * New `ui/auth/GoogleSignInClient.kt` requests a Google ID token with `GetGoogleIdOption` (`filterByAuthorizedAccounts=false`, `autoSelect=false`, `serverClientId=BuildConfig.GOOGLE_WEB_CLIENT_ID`) and maps cancellation, no-account, provider, and parsing errors to readable messages.
  * `LoginViewModel.onGoogleIdToken` exchanges the token through the existing `AuthRepository.signInWithGoogle`; `reportGoogleError` surfaces failures. `LoginScreen` supplies an Activity context, wires the callback, and keeps the button disabled while a sign-in is pending.
  * The Google button renders only when both public BuildConfig IDs are non-blank.
* **Config verification:** `GOOGLE_ANDROID_CLIENT_ID` in `backend/.env` is present (72 chars, `*.apps.googleusercontent.com`); the same public value was copied to `android/local.properties`; the backend was restarted. A dummy ID token now returns `401 Invalid Google credential` (configured) instead of `503`.
* **Live verification (physical device):** Galaxy S23 Ultra `SM-S918B`, Android 16 (SDK 36), Play Services 26.48.31. USB reverse mapped `127.0.0.1:5000`; the debug app used `http://127.0.0.1:5000/api`. Google sign-in with `fropachino@gmail.com` created exactly one Google-only student, returned to the dashboard, and logged `POST /api/auth/google -> 200` plus `GET /api/auth/me -> 200`. A second sign-in reused the same user (1 matching row, 1 distinct `google_id`, total users unchanged at 6). Password login for the Google-only account returns `401`.
* **Tests:** 16 JVM (added the Google exchange repository test) and 16 instrumented Compose (added the Google button callback test) passing on the phone; backend remains 72 and frontend 3.
* **Caveat:** the API 36 AOSP emulator cannot complete Credential Manager (no Play Services). Phone testing requires `internlog.apiBaseUrl=http://127.0.0.1:5000/api` plus `adb reverse tcp:5000 tcp:5000`; `local.properties` stays ignored.

### Session 8: Hardening Increment
* **Timestamp:** 2026-12-07
* **Branch:** `feature/hardening` → merged into `develop`; later released to `main` in Session 9.
* **CORS and rate limits:** `CORS_ORIGINS` allowlist; per-IP fixed-window limiters on `/api` (`GLOBAL_RATE_LIMIT_MAX`, default 1200/15 min) and `/api/auth` (`AUTH_RATE_LIMIT_MAX`, default 100/15 min) with `429` + `Retry-After`; optional `TRUST_PROXY`.
* **Transactions/persistence:** `transaction()` helper (`BEGIN`/`COMMIT`/`ROLLBACK`, nested joins, synchronous only); persistence deferred to commit; atomic temp-file rename with direct-write fallback; log/profile/auth multi-writes wrapped.
* **Token versions and cleanup:** `users.token_version` migration + JWT claim; password change/reset increment it; auth middleware rejects older versions; `revoked_tokens.expires_at`; cleanup at startup and every 6 hours; legacy rows pruned after 7 days.
* **Pagination:** `page`/`limit` on `/logs`, `/journals`, `/reports/weeks`; `pagination` metadata; web and Android load-more; invalid limits return `400`.
* **Scheduler locking:** atomic filesystem lock per reminder date (`schedulerLockService`), kept for `SCHEDULER_LOCK_TTL_MINUTES` (default 120) after success, released on failure.
* **Android release:** optional signing from ignored `android/keystore.properties`; release manifest `usesCleartextTraffic=false` + system-only network config; `keystore.properties.example`; `assembleRelease` verified.
* **Tests:** new `backend/tests/hardening.test.js` (8 tests). Totals: 80 backend, 3 frontend, 16 Android JVM, 16 instrumented. Smoke-checked CORS and pagination on the running backend.
* **Residual risk:** `sql.js` remains single-writer; the scheduler lock only coordinates same-host processes. Release signing needs a real keystore; per-process rate limiters do not share state.

### Session 9: Release Merge, Tag, and Submission Audit
* **Timestamp:** 2026-12-09
* **Release:** `develop` merged into `main` with `--no-ff`; tag `increment-4-submission` created and pushed; `develop` synced with `main`.
* **Housekeeping:** `.gitignore` now ignores runtime scheduler lock files (`backend/data/.internlog-scheduler-locks/`, `*.tmp`); working tree clean.
* **Final audit:** backend 80 pass, frontend 3 pass + build, Android 16 JVM + 16 instrumented (API 36 AVD), `assembleRelease` succeeds with `usesCleartextTraffic=false`, CORS/pagination smoke checks pass.
* **Submission status:** complete for the implemented scope. Residual risks remain documented: `sql.js` single-writer, per-process rate limits, unsigned release until a keystore is supplied, and web Google live login not completed.

### Session 10: Spring Boot Migration and Hardening Release
* **Timestamp:** 2026-12-09
* **Branches and PRs:**
  * `hardening/spring-boot-foundation` → PR [#7](https://github.com/Pochyy/InternLog/pull/7), merged into `develop`.
  * `hardening/frontend-resilience` → PR [#8](https://github.com/Pochyy/InternLog/pull/8), merged into `develop`.
  * `test/core-feature-tests` → PR [#9](https://github.com/Pochyy/InternLog/pull/9), merged into `develop` with the Google success test and documentation.
  * `release/increment-5` → PR [#10](https://github.com/Pochyy/InternLog/pull/10), merged into `main`; the verified `develop` history is now on `main`.
* **Backend migration:** Express/sql.js replaced with Spring Boot 3.5.16 (Java 17), Spring Security JWT, Spring Data JPA/H2, Bean Validation, a global exception handler, and PDFBox.
  * Packages: `common`, `config`, `controller`, `domain`, `dto`, `repo`, `service`; entry point `InternLogApplication`.
  * `ApiResponse` keeps the `{success, message, data}` envelope; `GlobalExceptionHandler` maps validation, auth, not-found, and controlled failures.
  * `JwtAuthFilter` validates signature, expiry, revoked-token rows, and `token_version`; `/api/**` is authenticated and student-role checked.
  * CORS is configured from `CORS_ORIGINS`; disallowed origins get `403`. Per-IP filters cover `/api` and `/api/auth`.
  * Multi-write flows are `@Transactional`; JPA constraints enforce unique profile/log/journal/week/report rows.
  * Gemini, Brevo, and Google clients use `RestClient` with 10-second timeouts and controlled error mapping.
  * H2 database files live under `backend/data/`; `JPA_DDL_AUTO=update` locally. Scheduler locking uses a `scheduler_locks` row.
* **Frontend:** unknown routes now render `NotFound`; authenticated `401` responses clear the token and redirect to `/login`.
* **Tests:** backend suite is **17/17 passing** (`mvnw.cmd test`): auth/security/CORS, logs/journals, reports/PDF, reminder failure, Gemini failure, Google success, Google failure. Frontend is **3/3** and builds. Android JVM tests remain **16/16**; instrumented tests were last verified at **16/16** on the physical Galaxy S23 Ultra and were not rerun in this session because no device was attached.
* **Runbook:** `run.ps1` now starts `mvnw.cmd spring-boot:run`; `backend/.env.example` documents `JWT_EXPIRES_HOURS`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `JPA_DDL_AUTO`.
* **Docs/report:** README, PROJECT_SUMMARY, RUNNING, Remaining-Features-Report, Hardening-Report, and the filled `InternLog-Lariosa-Vinzent-G01-Hardening.pdf` are updated for the Spring Boot stack.

---

## 3. Architecture & Code Conventions

### 3.1 Backend Patterns (`backend/`)
* **Framework:** Spring Boot 3.5.16 (Java 17), started by `backend/src/main/java/com/internlog/InternLogApplication.java` on port `5000`.
* **Packages:**
  * `config/` — `AppProperties`, `JwtService`, `JwtAuthFilter`, `SecurityConfig`, `RateLimitFilter`, `HttpClientFactory`.
  * `controller/` — auth, user, profile, log, journal, report, reminder, health.
  * `service/` — auth, metrics, log, journal, report, PDF, Gemini, email, reminder, Google, seed, token cleanup, scheduler lock.
  * `domain/` — JPA entities; `repo/` — Spring Data repositories; `dto/Dtos.java` — request/response records.
  * `common/` — `ApiResponse`, `ApiException`, `GlobalExceptionHandler`, date/page/text helpers.
* **Database:** Spring Data JPA with H2. Configure with `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `JPA_DDL_AUTO`. Runtime files live under `backend/data/` and are ignored.
* **Security:** `JwtAuthFilter` validates the bearer token, revoked-token blocklist, expiry, and `token_version`; `/api/**` requires authentication and the `student` role.
* **Transactions:** multi-write flows use `@Transactional`; do not split an atomic flow across service methods without one.
* **Response Format:** controllers return `ApiResponse<T>`; keep the envelope consistent:
  ```json
  {
    "success": true,
    "message": "Human readable status message",
    "data": { }
  }
  ```
* **Errors:** throw `ApiException(status, message)` for controlled failures; validation errors are mapped by `GlobalExceptionHandler`. Never return a raw exception or stack trace.
* **External clients:** Gemini, Brevo, and Google use `RestClient` with the shared 10-second timeout factory; map upstream failures to controlled `502`/`504` or provider-specific messages.
* **Tests:** `backend/src/test/java/com/internlog/` uses `IntegrationTestSupport`, in-memory H2, MockMvc, and MockWebServer. Run `.\mvnw.cmd test` from `backend`.

### 3.2 Frontend Patterns (`frontend/`)
* **Framework:** React 18 with Vite (`frontend/src/App.jsx`).
* **Routing & Guards:** React Router v6. Protected pages must be wrapped with `<ProtectedRoute allowedRoles={['student']}>`.
* **State Management:** `AuthContext.jsx` exposes `user`, `ojtProfile`, `setOjtProfile`, `loading`, `isAuthenticated`, `login`, `register`, and `logout`.
* **API Communication:** Use `apiRequest(endpoint, options)` in `frontend/src/api.js`. It automatically injects `Authorization: Bearer <token>` from `localStorage.getItem('internlog_token')`.
* **Styling Tokens:** Defined in `frontend/src/index.css`:
  * Primary Palette: Deep Navy & Productivity Teal (`#0D9488`, `#134E4A`, `#CCFBF1`)
  * Accent: Warm Amber (`#F59E0B`, `#FEF3C7`)
  * Layout: Bento Grid (`.bento-grid`, `.bento-card`, `.bento-span-*`)
  * Forms: Split-screen auth layout (`.auth-split-layout`, `.auth-showcase-panel`, `.auth-card`)

---

## 4. Current Database Schema Summary

The schema is implemented by JPA entities in `backend/src/main/java/com/internlog/domain/` and generated by Hibernate against H2. `JPA_DDL_AUTO=update` keeps the local schema current; `SEED_DEMO=false` disables the demo seed. The logical tables are unchanged from the feature design, with the Spring Boot names below.

1. **`users` Table:**
   * Columns: `user_id` (TEXT PK), `google_id` (TEXT UNIQUE), `email` (TEXT UNIQUE NOT NULL), `full_name` (TEXT NOT NULL), `password_hash` (TEXT NOT NULL), `role` (TEXT DEFAULT 'student'), `profile_picture_url` (TEXT), `student_id_number` (TEXT), `contact_number` (TEXT), `academic_program` (TEXT), `created_at` (TEXT NOT NULL), `updated_at` (TEXT), `last_login_at` (TEXT), `token_version` (INTEGER DEFAULT 0).
2. **`ojt_profiles` Table:**
   * Columns: `profile_id` (TEXT PK), `user_id` (TEXT UNIQUE FK -> users), `company_name` (TEXT NOT NULL), `required_hours` (REAL DEFAULT 300), `rendered_hours` (REAL DEFAULT 0, cache), `start_date` (TEXT NOT NULL), `working_days` (TEXT NOT NULL), `estimated_completion_date` (TEXT, cache), `updated_at` (TEXT NOT NULL).
3. **`revoked_tokens` Table:**
   * Columns: `token` (TEXT PK), `revoked_at` (TEXT NOT NULL), `expires_at` (TEXT). Cleanup prunes rows after their JWT expiry.
4. **`password_reset_tokens` Table:**
   * Columns: `reset_id` (TEXT PK), `user_id` (TEXT FK -> users), `token_hash` (TEXT UNIQUE NOT NULL), `expires_at` (TEXT NOT NULL), `used_at` (TEXT), `created_at` (TEXT NOT NULL).
5. **`daily_time_logs` Table:**
   * Columns: `log_id` (TEXT PK), `user_id` (TEXT FK -> users), `log_date` (TEXT NOT NULL), `time_in` (TEXT NOT NULL), `time_out` (TEXT), `break_minutes` (INTEGER DEFAULT 60), `rendered_minutes` (INTEGER DEFAULT 0), `status` (`in_progress` or `completed`), `created_at`, `updated_at`.
   * Unique constraint: `(user_id, log_date)`.
6. **`journal_entries` Table:**
   * Columns: `journal_id` (TEXT PK), `user_id` (TEXT FK -> users), `entry_date` (TEXT NOT NULL), `raw_notes` (TEXT NOT NULL), `polished_content` (TEXT), `skills_learned` (TEXT), `challenges_encountered` (TEXT), `ai_assisted` (INTEGER DEFAULT 0), `created_at`, `updated_at`.
   * Unique constraint: `(user_id, entry_date)`.
7. **`weekly_reports` Table:**
   * Columns: `report_id` (TEXT PK), `user_id` (TEXT FK -> users), `week_start` (TEXT NOT NULL), `week_end` (TEXT NOT NULL), `total_minutes` (INTEGER DEFAULT 0), `summary` (TEXT NOT NULL), `created_at`, `updated_at`.
   * Unique constraint: `(user_id, week_start)`; index `(user_id, week_start)`.
8. **`notification_logs` Table:**
   * Columns: `notification_id` (TEXT PK), `user_id` (TEXT FK -> users), `notification_type` (`unlogged_day` or `pending_weekly_report`), `reference_date` (TEXT NOT NULL), `sent_at` (TEXT), `status` (`pending`/`sent`/`failed`), `provider_message_id` (TEXT), `error_message` (TEXT).
   * Unique constraint: `(user_id, notification_type, reference_date)`.

9. **`scheduler_locks` Table:**
   * Columns: `lock_name` (TEXT PK), `expires_at` (TIMESTAMP NOT NULL). Used by `SchedulerLockService` to make reminder batches exclusive.

Google identity: `users.google_id` is unique, never returned by the API, and enforced by a partial unique index on migrated databases.

Shared services:

* `service/MetricsService.java` — rendered minutes/hours, remaining, percentage, actual-average forecast, profile cache, working-day helpers.
* `service/GeminiService.java` — Gemini REST client, journal polish, weekly summary, timeout, per-user AI limit, missing-key handling.
* `service/ReportService.java` — week validation, aggregation, saved reports, PDF detail assembly.
* `service/PdfService.java` — PDFBox A4 weekly report.
* `service/EmailService.java` — Brevo client with controlled failures.
* `service/ReminderService.java` — reminder checks, notification logs, scheduler.
* `service/GoogleAuthService.java` — OAuth URL, state, code exchange, ID token verification.
* `service/SchedulerLockService.java` — atomic database lock for scheduled reminder runs.
* `service/TokenCleanupService.java` — periodic revoked-token pruning.
* `config/RateLimitFilter.java` — per-IP fixed-window limiters.
* `common/PageParams.java` — page/limit parsing and metadata.

The `scheduler_locks` table stores a lock name and expiry; it replaces the old same-host lock file and coordinates reminder runs through the database.

---

## 5. Next Steps & Roadmap

Increment 4 and the Spring Boot hardening increment are implemented, tested, and released through `develop` into `main` via PR #10; the hardened release is on `main`.

### 5.1 Completed in Increment 4
* Weekly report compilation with editable Gemini summaries and saved reports.
* Real PDF export with downloadable filenames.
* Brevo reminders with duplicate prevention, retryable failures, scheduler, and a safe manual trigger.
* Google OAuth web sign-in plus the Android ID-token backend path.
* Android client covering auth, dashboard, OJT setup, time logs, journals + AI, profile, reports, and PDF share.
* Regression coverage for Increments 1–3 plus the new report, reminder, Google, and hardening suites. Final totals: 17 backend, 3 frontend, 16 Android JVM, and 16 instrumented Compose tests.

### 5.2 Spring Boot Hardening (completed)
1. Spring Boot 3.5 migration with Spring Security, JPA/H2, Bean Validation, and global error handling — done.
2. Transactional writes and database constraints — done.
3. Pagination for logs, journals, and report weeks — done (API + web/Android load-more).
4. `token_version` revocation + revoked-token cleanup — done.
5. General API rate limiting — done (`/api` + `/api/auth`).
6. Android release signing + network hardening — done (keystore input + cleartext-off release manifest).
7. Database scheduler locking — done via `scheduler_locks`.
8. Frontend 404 route and 401 redirect — done.

Operational follow-ups: configure `CORS_ORIGINS` for the deployed origin, tune rate limits, provide a release keystore, and keep the API single-instance unless the database and rate limiting are moved to shared infrastructure.

### 5.3 Pending External Configuration
* **Android Google Sign-In: complete.** The client ID is verified and configured in `backend/.env` and `android/local.properties`; the Credential Manager flow is implemented and was live-verified on a physical Galaxy S23 Ultra (Android 16, Play Services) with `fropachino@gmail.com`. The API 36 AOSP emulator still cannot complete Credential Manager because it has no Play Services.
* **Google web live login:** the consent screen is reachable; completing it needs a signed-in Google account in the test browser.
* **Second Android OS configuration:** only the API 36 AVD exists; no second image was downloaded.

### 5.4 Exact Verification Commands
```powershell
cd backend; .\mvnw.cmd test
cd frontend; npm test; npm run build
cd android; .\gradlew.bat assembleDebug; .\gradlew.bat test; .\gradlew.bat connectedAndroidTest
```

### 5.5 Completed in Increment 3
* Daily time in/time out with chronological validation, duplicate-date prevention, break deduction, edit/delete, and active-session rules.
* Live rendered/remaining/percentage metrics and actual-average completion forecast.
* Daily journal CRUD with keyword and date-range search.
* Gemini AI draft endpoint with human-in-the-loop review and graceful failure states.
* Responsive Time Logs and Journal workspaces.
* Regression coverage for Increments 1 and 2.
* Completion report and screenshot evidence.

### 5.6 Recommended Follow-Up
* Re-run the phone Google check after changing OAuth clients or signing keys.
* Re-run the Android suite after any design-system changes.
* Complete live Gemini, Brevo, and web Google checks when credentials/consent are available.

### 5.3 Live AI Verification Note
The AI endpoint and UI flow are implemented and covered by backend tests using a Gemini-compatible mock. A live Google AI Studio key must be placed in `backend/.env` as `GEMINI_API_KEY` before claiming live Gemini verification in the final report. Never commit the key.

### 5.4 Increment 3 Artifacts
* Design: `docs/superpowers/specs/2026-12-02-increment-3-design.md`
* Plan: `docs/superpowers/plans/2026-12-02-increment-3-core.md`
* Screenshots: `docs/screenshots/increment3/`
* Report: `docs/Increment-3-Completion-Report.pdf`
* Integration branch: `Increment-3`
* Release tag: `increment-3-submission`

---

## 6. How the Next AI Should Update This File

When any AI assistant works on this project:
1. Append an entry to **Section 2 (Session Changelog & Ledger)** detailing:
   * Session number and date.
   * Features implemented, modified, or debugged.
   * Any files added or deleted.
   * Testing outcomes.
2. Update **Section 4 (Database Schema)** if tables or columns were added.
3. Update **Section 5 (Next Steps)** by crossing off completed tasks and adding new ones.
