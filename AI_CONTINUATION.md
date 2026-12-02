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

## 3. Architecture & Code Conventions

### 3.1 Backend Patterns (`backend/`)
* **Framework:** Express.js (`backend/src/server.js`) listening on port `5000`.
* **Database Driver:** `sql.js` (`backend/src/config/db.js`).  
  * *Important:* SQLite runs in-memory and exports to `backend/data/internlog.db` via `saveDatabase()`.
  * Always use the exported helper functions:
    * `queryOne(sql, params)`: returns single object or `null`.
    * `queryAll(sql, params)`: returns array of objects.
    * `execute(sql, params)`: runs mutation and automatically calls `saveDatabase()`.
* **Authentication Middleware:** `backend/src/middleware/auth.js`
  * `authenticateToken`: extracts Bearer token, verifies JWT, checks against `revoked_tokens` table.
  * `requireRole(...roles)`: RBAC guard. Default: `requireRole('student')`.
* **Response Format:** Always adhere to consistent JSON structure:
  ```json
  {
    "success": true, // or false
    "message": "Human readable status message",
    "data": { ... } // optional payload
  }
  ```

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

The database is defined in `backend/src/config/db.js`. `DB_PATH` is environment-configurable for tests, and `SEED_DEMO=false` disables the demo seed.

1. **`users` Table:**
   * Columns: `user_id` (TEXT PK), `google_id` (TEXT UNIQUE), `email` (TEXT UNIQUE NOT NULL), `full_name` (TEXT NOT NULL), `password_hash` (TEXT NOT NULL), `role` (TEXT DEFAULT 'student'), `profile_picture_url` (TEXT), `student_id_number` (TEXT), `contact_number` (TEXT), `academic_program` (TEXT), `created_at` (TEXT NOT NULL), `updated_at` (TEXT), `last_login_at` (TEXT).
2. **`ojt_profiles` Table:**
   * Columns: `profile_id` (TEXT PK), `user_id` (TEXT UNIQUE FK -> users), `company_name` (TEXT NOT NULL), `required_hours` (REAL DEFAULT 300), `rendered_hours` (REAL DEFAULT 0, cache), `start_date` (TEXT NOT NULL), `working_days` (TEXT NOT NULL), `estimated_completion_date` (TEXT, cache), `updated_at` (TEXT NOT NULL).
3. **`revoked_tokens` Table:**
   * Columns: `token` (TEXT PK), `revoked_at` (TEXT NOT NULL).
4. **`password_reset_tokens` Table:**
   * Columns: `reset_id` (TEXT PK), `user_id` (TEXT FK -> users), `token_hash` (TEXT UNIQUE NOT NULL), `expires_at` (TEXT NOT NULL), `used_at` (TEXT), `created_at` (TEXT NOT NULL).
5. **`daily_time_logs` Table:**
   * Columns: `log_id` (TEXT PK), `user_id` (TEXT FK -> users), `log_date` (TEXT NOT NULL), `time_in` (TEXT NOT NULL), `time_out` (TEXT), `break_minutes` (INTEGER DEFAULT 60), `rendered_minutes` (INTEGER DEFAULT 0), `status` (`in_progress` or `completed`), `created_at`, `updated_at`.
   * Unique constraint: `(user_id, log_date)`.
6. **`journal_entries` Table:**
   * Columns: `journal_id` (TEXT PK), `user_id` (TEXT FK -> users), `entry_date` (TEXT NOT NULL), `raw_notes` (TEXT NOT NULL), `polished_content` (TEXT), `skills_learned` (TEXT), `challenges_encountered` (TEXT), `ai_assisted` (INTEGER DEFAULT 0), `created_at`, `updated_at`.
   * Unique constraint: `(user_id, entry_date)`.

Shared services:

* `backend/src/services/metricsService.js` — rendered minutes/hours, remaining, percentage, actual-average forecast, profile cache.
* `backend/src/services/geminiService.js` — Gemini REST client, timeout, rate limit, missing-key handling.

---

## 5. Next Steps & Recommended Increment 4 Roadmap

Increment 3 is implemented, tested, documented, and ready for final release.

### 5.1 Completed in Increment 3
* Daily time in/time out with chronological validation, duplicate-date prevention, break deduction, edit/delete, and active-session rules.
* Live rendered/remaining/percentage metrics and actual-average completion forecast.
* Daily journal CRUD with keyword and date-range search.
* Gemini AI draft endpoint with human-in-the-loop review and graceful failure states.
* Responsive Time Logs and Journal workspaces.
* Regression coverage for Increments 1 and 2.
* Completion report and screenshot evidence.

### 5.2 Recommended Increment 4
1. **Weekly Report Compilation (`FR-4.1` – `FR-4.4`):**
   * Aggregate daily logs and journals by training week.
   * Compute weekly rendered hours.
   * Generate a Gemini executive summary for the week.
   * Allow the student to review and edit the summary.
2. **Printable PDF Export (`FR-4.5`):**
   * Standard school-ready report layout.
   * Student metadata, company information, daily logs, and weekly summary.
3. **Brevo Email Reminders (`FR-5.1` – `FR-5.5`):**
   * Evening unlogged-day reminders.
   * End-of-week pending-report reminders.
   * Notification log to prevent duplicate alerts.
4. **Security Hardening:**
   * Add a `token_version` claim so password changes/resets invalidate all active sessions.
5. **Final Release:**
   * Google OAuth 2.0.
   * Companion Android client.
   * Final SRS alignment review and deployment hardening.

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
