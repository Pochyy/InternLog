# InternLog Increment 4 — Remaining Features & Parity Report

**Date:** December 6, 2026  
**Branch integrated:** `develop` (all Increment 4 work merged; `main` remains at `a81cd63`)  
**Scope:** FR-4.1–4.5 weekly reports, FR-5.1–5.5 Brevo reminders, FR-1.1 Google OAuth 2.0, and the companion Android client with student-workflow parity.

---

## 1. Feature Status

| FR | Feature | Status | Evidence |
| :--- | :--- | :--- | :--- |
| FR-4.1 | Weekly report compilation from daily logs and journals | Complete | `reportService`, `reports.test.js`, live `/reports` |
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
| Android | Auth, dashboard, OJT setup, time logs, journals + AI, profile, reports + PDF | Complete | 15 JVM + 15 instrumented tests; emulator walkthrough |
| Android Google | Native Google Sign-In | Client ID verified/configured; Credential Manager flow **pending approval** | Button hidden; backend ID-token path implemented and tested |

---

## 2. Test Evidence

| Suite | Command | Result |
| :--- | :--- | :--- |
| Backend | `cd backend; npm test` | **72 passing, 0 failing** |
| Frontend | `cd frontend; npm test` | **3 passing** |
| Frontend build | `cd frontend; npm run build` | Vite build succeeds |
| Android JVM | `cd android; .\gradlew.bat test` | **15 passing** |
| Android instrumented | `cd android; .\gradlew.bat connectedAndroidTest` | **15 passing** on API 36 AVD `yt2mp3` |
| Android build | `cd android; .\gradlew.bat assembleDebug` | Debug APK produced |

Backend additions: `reports.test.js` (10), `reminders.test.js` (10), `googleAuth.test.js` (8). All provider calls in tests target local mocks.

---

## 3. Live vs Mocked Matrix

| Integration | Automated | Live run | Outcome |
| :--- | :--- | :--- | :--- |
| Gemini weekly summary | Local HTTP mock | Exactly 1 call | Success; model `gemini-3.5-flash-lite`; 534-character draft; `persisted: false` |
| Brevo email | Local HTTP mock | Exactly 1 send | HTTP 201; message id `<202612061137.63215301752@smtp-relay.mailin.fr>` |
| Google OAuth web | Mock token/tokeninfo | Consent URL + callback states | Sign-in page reached; live login not completed (no Google session in the automation browser) |
| Google OAuth Android | Mock tokeninfo | Not run | Pending Android OAuth client; AOSP image also lacks Play Services |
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

`gh` is not installed and the browser's GitHub session was not signed in, so **no pull requests were created**. Each branch was pushed, merged locally into `develop` with `--no-ff`, re-tested, and `develop` was pushed.

| Branch | Compare URL |
| :--- | :--- |
| `feature/weekly-reports` | `https://github.com/Pochyy/InternLog/compare/develop...feature/weekly-reports` |
| `feature/brevo-reminders` | `https://github.com/Pochyy/InternLog/compare/develop...feature/brevo-reminders` |
| `feature/google-oauth` | `https://github.com/Pochyy/InternLog/compare/develop...feature/google-oauth` |
| `feature/android-foundation` | `https://github.com/Pochyy/InternLog/compare/develop...feature/android-foundation` |
| `feature/android-dashboard-time-logs` | `https://github.com/Pochyy/InternLog/compare/develop...feature/android-dashboard-time-logs` |
| `feature/android-journals-ai` | `https://github.com/Pochyy/InternLog/compare/develop...feature/android-journals-ai` |
| `feature/android-profile-reports` | `https://github.com/Pochyy/InternLog/compare/develop...feature/android-profile-reports` |
| `fix/android-resume-refresh` | `https://github.com/Pochyy/InternLog/compare/develop...fix/android-resume-refresh` |
| `fix/android-pdf-download` | `https://github.com/Pochyy/InternLog/compare/develop...fix/android-pdf-download` |
| `fix/android-ojt-edit-entry` | `https://github.com/Pochyy/InternLog/compare/develop...fix/android-ojt-edit-entry` |

`develop` was not merged into `main`.

---

## 6. Pending External Configuration

**Android Google Sign-In — update 2026-12-07**

The Android OAuth client ID was verified (72 characters, `*.apps.googleusercontent.com`) and is now configured in:

1. `backend/.env` → `GOOGLE_ANDROID_CLIENT_ID` (running backend restarted and verified: the Android path returns `401 Invalid Google credential` for a bad token, not `503`)
2. `android/local.properties` → `google.android.client.id` (matches the backend value)
3. `android/local.properties` → `google.android.serverClientId` (public web client ID)

The debug BuildConfig now contains both non-blank client IDs. The backend `id_token` endpoint accepts the Android and web audiences.

**Still pending approval:** the Android Credential Manager UI flow is not implemented, so the Google button remains hidden. Implementing it also needs a Play-enabled device/emulator for a live check; the installed AOSP image has no Play Services.

**Google web live login** reached Google's sign-in prompt but could not complete because the automation browser had no signed-in Google account. The consent URL, state, redirect URI, callback error handling, code exchange, and account linking are implemented and covered by mocked tests.

---

## 7. Known Limitations

- Google web live login is not proven end to end on this machine (requires an interactive Google account).
- Android Google Sign-In: the client ID is verified/configured, but the Credential Manager UI flow is not implemented (button hidden) and a live check requires a Play-enabled device/emulator.
- Only one Android OS configuration (API 36 AOSP) is available.
- Reminders are disabled locally; scheduled delivery was verified through tests, not live ticks.
- Demo database drift: existing local data had no logs in `2026-11-23`..`2026-11-29`, so that week correctly reported 0.0 h.
- `frontend/.env.local` must exist before starting Vite for the Google button to render.
- `android/local.properties` is machine-specific and ignored.

---

## 8. Deferred Hardening Queue (not implemented)

1. CORS origin restriction.
2. `sql.js` transaction/persistence refactor.
3. Pagination for logs, journals, and report lists.
4. Token-version session revocation and revoked-token cleanup.
5. General API rate limiting beyond AI endpoints.
6. Android release signing and network hardening.
7. Multi-instance scheduler locking.

No hardening branch or Hardening Report was created, per the approved plan.

---

## 9. Environment Used

| Item | Value |
| :--- | :--- |
| Node / npm | v22.23.2 / 10.9.8 |
| JDK | 17 (`Eclipse Adoptium`) |
| Android SDK | `C:\Users\lario\AppData\Local\Android\Sdk` |
| AVD | `yt2mp3`, API 36, x86_64 (`android-36/default`) |
| Gradle | 8.14.3 wrapper |
| Backend / frontend | `http://localhost:5000` / `http://localhost:5173` |
| Emulator API base | `http://10.0.2.2:5000/api` |
