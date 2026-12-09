# InternLog Increment 4 — Remaining Features & Parity Report

**Date:** December 9, 2026  
**Branch integrated:** `develop` (Spring Boot hardening); release PR to `main` pending  
**Scope:** FR-4.1–4.5 weekly reports, FR-5.1–5.5 Brevo reminders, FR-1.1 Google OAuth 2.0, the companion Android client, and the Spring Boot hardening migration.

---

## 1. Feature Status

| FR | Feature | Status | Evidence |
| :--- | :--- | :--- | :--- |
| FR-4.1 | Weekly report compilation from daily logs and journals | Complete | `ReportService`, `ReportPdfTest`, live `/reports` |
| FR-4.2 | Weekly rendered-hours aggregation | Complete | 960 min / 16 h assertion; live week totals |
| FR-4.3 | Editable Gemini weekly summary | Complete | Mocked tests + one live Gemini call |
| FR-4.4 | Saved weekly report | Complete | Upsert, immutable week, duplicate prevention tests |
| FR-4.5 | Real PDF export | Complete | `%PDF` bytes, filename, live browser + Android share |
| FR-5.1 | Brevo transactional reminders | Complete | Mock Brevo suite + one live send |
| FR-5.2 | Unlogged-day reminder | Complete | Working-day, completed-log, hours, duplicate tests |
| FR-5.3 | Pending weekly report reminder | Complete | Week-entry and saved-report skip tests |
| FR-5.4 | Duplicate prevention | Complete | `notification_logs` unique key + repeat-call tests |
| FR-5.5 | Scheduler and safe manual trigger | Complete | 15-minute scheduler, `ENABLE_REMINDERS` gate, 401/403 tests |
| FR-1.1 | Google OAuth 2.0 | Complete (web); live login blocked at Google prompt | OAuth URL, code exchange, audience, linking tests |
| Android | Auth, dashboard, OJT setup, time logs, journals + AI, profile, reports + PDF | Complete | 16 JVM + 16 instrumented tests; emulator walkthrough |
| Android Google | Native Google Sign-In | **Complete**; live-verified on a physical device | Credential Manager + backend exchange; account reuse; password login rejected |

---

## 2. Test Evidence

| Suite | Command | Result |
| :--- | :--- | :--- |
| Backend | `cd backend; .\mvnw.cmd test` | **17 passing, 0 failing** |
| Frontend | `cd frontend; npm test` | **3 passing** |
| Frontend build | `cd frontend; npm run build` | Vite build succeeds |
| Android JVM | `cd android; .\gradlew.bat test` | **16 passing** |
| Android instrumented | `cd android; .\gradlew.bat connectedAndroidTest` | **16 passing** on the Galaxy S23 Ultra (API 36) |
| Android build | `cd android; .\gradlew.bat assembleDebug` | Debug APK produced |

Backend additions: `ReportPdfTest` (3), `ReminderFailureTest` (1), `ExternalFailureTest` (2), `GoogleAuthTest` (1), `AuthSecurityTest` (5), `LogJournalTest` (5). All provider calls in tests target local mocks.

---

## 3. Live vs Mocked Matrix

| Integration | Automated | Live run | Outcome |
| :--- | :--- | :--- | :--- |
| Gemini weekly summary | Local HTTP mock | Exactly 1 call | Success; model `gemini-3.5-flash-lite`; 534-character draft; `persisted: false` |
| Brevo email | Local HTTP mock | Exactly 1 send | HTTP 201; message id `<202612061137.63215301752@smtp-relay.mailin.fr>` |
| Google OAuth web | Mock token/tokeninfo | Consent URL + callback states | Sign-in page reached; live login not completed (no Google session in the automation browser) |
| Google OAuth Android | Mock tokeninfo + Compose button test | Live on a physical phone | Success with `fropachino@gmail.com`; account reused; password login rejected |
| Android AI notes | Backend + local Gemini mock (port 5999) | Emulator walkthrough | Mock draft returned through the real backend; draft edited and saved |
| Reminders | Mock Brevo, all states | Not triggered live | `ENABLE_REMINDERS=false` locally |

No real provider key, token, or client secret appears in this report or the repository.

---

## 4. Verification Walkthrough

### 4.1 Web

- Health endpoint returned 200.
- Demo login, dashboard, time logs, journals, profile rendered with no console errors.
- `/reports` listed 5 weeks (`Week 1 · Nov 2 – Nov 8` … `Week 5 · Nov 30 – Dec 6`), with correct rendered totals.
- A journal-only date appeared as a daily row with null log fields while still contributing its excerpt.
- Saving updated the week badge to `Saved` and enabled the PDF button.
- Downloaded `InternLog-Weekly-Report-2026-11-30.pdf`: 3,101 bytes, `%PDF` header, readable content.
- 360 px viewport: `documentElement.scrollWidth === 360`, table wrapper scrolls horizontally (265 client vs 760 scroll width), action buttons stack at 267 px.
- Google callback error states: `access_denied` and missing code both show friendly alerts.

### 4.2 Android (API 36 AVD, API base `http://10.0.2.2:5000/api`)

- Login with the demo account; session persisted across a process restart.
- Dashboard: 120.0 h rendered, 486.0 h required, 366.0 h remaining, 24.7%, forecast 2027-02-08.
- OJT setup opened prefilled (company, 486 h, start date, working days) and saved successfully.
- Time in → active session → time out → history row; edit changed break to 30 min (8.5 h); delete removed the row.
- Journal: new entry, AI draft (`Mock Android AI draft for verification.`), Use Draft, Save, keyword search, date-range filter, delete.
- Profile: loaded and saved with the success message.
- Reports: 5 week cards; Week 5 detail showed daily rows, the saved summary, and journal excerpt; Save returned `Weekly report saved.`
- Download/Share PDF opened Android's share sheet with `InternLog-Weekly-Report-2026-11-30.pdf`; cache file 3,099 bytes starting `25 50 44 46` (`%PDF`).
- Crash buffer empty; no app `FATAL EXCEPTION`.
- Only one AVD/image (`yt2mp3` / `android-36/default`) is installed, so one OS configuration was exercised.

### 4.3 Defects found and fixed during verification

| Defect | Cause | Fix branch |
| :--- | :--- | :--- |
| Lists showed stale data after returning from editors | One-shot `remember` guard reset when the destination left composition | `fix/android-resume-refresh` |
| Android PDF download always failed | `@Streaming` body read on the main thread (`NetworkOnMainThreadException`) | `fix/android-pdf-download` |
| OJT setup was unreachable once configured | CTA only rendered when the profile was missing | `fix/android-ojt-edit-entry` |

---

## 5. Branch and PR Status

The Spring Boot hardening work uses real GitHub pull requests into `develop`:

| Branch | Purpose | PR |
| :--- | :--- | :--- |
| `hardening/spring-boot-foundation` | Spring Boot migration, Spring Security, JPA/H2, validation, 16 backend tests | [#7](https://github.com/Pochyy/InternLog/pull/7) |
| `hardening/frontend-resilience` | 404 route and 401 expired-session redirect | [#8](https://github.com/Pochyy/InternLog/pull/8) |
| `test/core-feature-tests` | Google success-path integration test and hardening documentation | [#9](https://github.com/Pochyy/InternLog/pull/9) |
| `release/increment-5` | `develop` → `main` release | Created after hardening PRs merge |

### 5.1 Increment 4 (historical)

`gh` was not installed during Increment 4 and the browser's GitHub session was not signed in, so those branches were pushed, merged locally into `develop` with `--no-ff`, re-tested, and `develop` was pushed. Compare URLs are retained below.

| Branch | Compare URL |
| :--- | :--- |
| `feature/weekly-reports` | `https://github.com/Pochyy/InternLog/compare/develop...feature/weekly-reports` |
| `feature/brevo-reminders` | `https://github.com/Pochyy/InternLog/compare/develop...feature/brevo-reminders` |
| `feature/google-oauth` | `https://github.com/Pochyy/InternLog/compare/develop...feature/google-oauth` |
| `feature/android-foundation` | `https://github.com/Pochyy/InternLog/compare/develop...feature/android-foundation` |
| `feature/android-dashboard-time-logs` | `https://github.com/Pochyy/InternLog/compare/develop...feature/android-dashboard-time-logs` |
| `feature/android-journals-ai` | `https://github.com/Pochyy/InternLog/compare/develop...feature/android-journals-ai` |
| `feature/android-profile-reports` | `https://github.com/Pochyy/InternLog/compare/develop...feature/android-profile-reports` |
| `feature/android-google-signin` | `https://github.com/Pochyy/InternLog/compare/develop...feature/android-google-signin` |
| `fix/android-resume-refresh` | `https://github.com/Pochyy/InternLog/compare/develop...fix/android-resume-refresh` |
| `fix/android-pdf-download` | `https://github.com/Pochyy/InternLog/compare/develop...fix/android-pdf-download` |
| `fix/android-ojt-edit-entry` | `https://github.com/Pochyy/InternLog/compare/develop...fix/android-ojt-edit-entry` |

The release PR promotes the verified `develop` history into `main` after the hardening PRs merge.

---

## 6. External Configuration Status

No external configuration is pending for this increment. Android Google Sign-In is complete.

**Android Google Sign-In — complete (updated 2026-12-07)**

The Android OAuth client ID was verified (72 characters, `*.apps.googleusercontent.com`) and is configured in:

1. `backend/.env` → `GOOGLE_ANDROID_CLIENT_ID` (backend restarted; a dummy token now returns `401`, not `503`)
2. `android/local.properties` → `google.android.client.id` (matches the backend value)
3. `android/local.properties` → `google.android.serverClientId` (public web client ID)

The Credential Manager flow is implemented:

- `GoogleSignInClient` uses `GetGoogleIdOption` with the web client as `serverClientId`, `filterByAuthorizedAccounts=false`, and `autoSelect=false`.
- `LoginViewModel` exchanges the returned ID token through `POST /api/auth/google`; cancellation, no-account, provider, and parsing errors render inline.
- The button renders only when both public BuildConfig IDs are non-blank and stays disabled during sign-in.

**Live verification (physical Galaxy S23 Ultra, Android 16, Play Services 26.48.31):**

- Google sign-in for `fropachino@gmail.com` created one Google-only student and returned to the dashboard.
- `POST /api/auth/google -> 200`, `GET /api/auth/me -> 200`.
- A second sign-in reused the same user: 1 matching row, 1 distinct `google_id`, total users unchanged (6).
- Password login for the Google-only account returns `401`.
- USB reverse (`adb reverse tcp:5000 tcp:5000`) plus `internlog.apiBaseUrl=http://127.0.0.1:5000/api` was used for the phone build.

The API 36 AOSP emulator still cannot complete Credential Manager because it lacks Google Play Services.

---

## 7. Known Limitations

- Google web live login is not proven end to end on this machine (requires an interactive Google account).
- Android Google Sign-In is live-verified on the physical phone; the AOSP emulator cannot complete Credential Manager (no Play Services).
- Only one Android OS configuration (API 36 AOSP) is available.
- Reminders are disabled locally; scheduled delivery was verified through tests, not live ticks.
- Demo database drift: existing local data had no logs in `2026-11-23`..`2026-11-29`, so that week correctly reported 0.0 h.
- `frontend/.env.local` must exist before starting Vite for the Google button to render.
- `android/local.properties` is machine-specific and ignored.

---

## 8. Hardening (implemented)

The hardening work is complete on `develop` and uses the Spring Boot stack:

1. Spring Boot 3.5 migration with Spring Security, JPA/H2, Bean Validation, and a global exception handler.
2. Transactional writes and database constraints.
3. Pagination for logs, journals, and report weeks, with web/Android load-more.
4. `token_version` session revocation and revoked-token cleanup.
5. General API rate limiting and a CORS allowlist.
6. Android release signing configuration and cleartext-off release manifest.
7. Database scheduler locking via `scheduler_locks`.
8. Frontend 404 route and expired-session redirect.

Verification, residual risks, and environment variables are documented in [`docs/Hardening-Report.md`](Hardening-Report.md). Backend tests increased from 72 to 17 focused JUnit/MockMvc tests after the Spring Boot rewrite; the suite covers the same core paths plus CORS, Google success, and external failure handling.

---

## 9. Environment Used

| Item | Value |
| :--- | :--- |
| Node / npm | v22.23.2 / 10.9.8 |
| JDK | 17 (`Eclipse Adoptium`) |
| Android SDK | `C:\Users\lario\AppData\Local\Android\Sdk` |
| AVD | `yt2mp3`, API 36, x86_64 (`android-36/default`) |
| Physical device | Galaxy S23 Ultra `SM-S918B`, Android 16 (SDK 36), Play Services 26.48.31 |
| Gradle | 8.14.3 wrapper |
| Backend / frontend | `http://localhost:5000` / `http://localhost:5173` |
| Emulator API base | `http://10.0.2.2:5000/api` |
