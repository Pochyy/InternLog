# Running InternLog

Quick runbook for the web app, API, reminders, Google sign-in, and the Android client.

---

## 1. Prerequisites

- **Java 17 (JDK)** for the Spring Boot backend and Android builds
- **Node.js 18 or newer**, **npm 9 or newer** for the frontend
- **Android SDK** with platform 36, build-tools, and an emulator image

Check:

```powershell
node --version
npm --version
java -version
```

The Android project pins Gradle 8.14.3 (wrapper), AGP 8.13.2, and Kotlin 2.2.21.

---

## Safe local demo (recommended for evaluation)

Use a fresh checkout without existing environment files, or copy only the source to a separate directory. Do not use the legacy launcher or point these commands at any existing database. The demo has no external provider credentials, uses loopback networking, and is discarded on shutdown.

In a PowerShell terminal from the repository root:

```powershell
cd backend
# Choose your own local-only password (12+ characters) and strong random JWT secret (32+).
$env:DEMO_PASSWORD = Read-Host "Local synthetic demo password"
$env:JWT_SECRET = Read-Host "Local synthetic JWT secret"
$env:BREVO_API_KEY = ""
$env:GEMINI_API_KEY = ""
$env:GOOGLE_CLIENT_ID = ""
$env:GOOGLE_CLIENT_SECRET = ""
$env:GOOGLE_ANDROID_CLIENT_ID = ""
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--spring.profiles.active=local-demo --spring.config.import= --spring.datasource.url=jdbc:h2:mem:internlog_demo --spring.jpa.hibernate.ddl-auto=create-drop --server.address=127.0.0.1 --server.port=5000 --app.seed-demo=true --app.reminders.enabled=false"
```

In a second terminal:

```powershell
cd frontend
npm ci
$env:VITE_API_URL = "http://localhost:5000/api"
npm run dev -- --host 127.0.0.1
```

Open http://localhost:5173 and sign in as `student.demo@example.invalid` using the local demo password you chose. The dataset is fictional and date-relative. AI, email verification for new accounts, and Google sign-in require separately configured providers; the pre-verified demo account avoids those dependencies. Stop both processes when finished.

### Optional isolated client contract checks

For a disposable demo backend only, start it on a dedicated port (for example, replace port 5000 with 15741 in the demo command). Then set the following in each test terminal:

```powershell
$env:INTERNLOG_ISOLATED_API = "http://127.0.0.1:15741/api"
$env:INTERNLOG_ISOLATED_DEMO_PASSWORD = Read-Host "The synthetic demo password"
```

Run `npm test` from `frontend/`, followed by `./gradlew.bat :app:testDebugUnitTest` from `android/`. The contract tests are opt-in and write synthetic attendance, journal and report data through the real clients; they skip when the variables are absent. They require a fresh or disposable demo database, never an existing configured database. The Android JVM test also verifies that changed journal content makes a saved report stale until it is reviewed again.
## 2. One-command Windows launcher

> Legacy launcher: it can install packages and use a persistent configured database. Do not run it against an existing database before a separately authorized migration, and do not run it merely to evaluate the project. The isolated demo above is the safer path.

From the repository root:

```powershell
.\run.ps1
```

If PowerShell blocks the script:

```powershell
powershell -ExecutionPolicy Bypass -File .\run.ps1
```

The launcher installs missing frontend dependencies, creates `backend/.env` from `.env.example` if needed, and starts the Spring Boot API and Vite in separate PowerShell windows.

URLs:

- Frontend: `http://localhost:5173`
- Backend health: `http://localhost:5000/api/health`

---

## 3. Manual start (two terminals)

> For a separately configured environment with an already initialized or authorized migrated schema. A fresh checkout with the default `validate` setting will not create the schema automatically. Use the isolated demo above for first-time evaluation. Set a unique strong JWT secret before startup; never run against existing data without a backup and migration authorization.

### Terminal 1 — Backend

```powershell
cd backend
Copy-Item .env.example .env   # first time only
.\mvnw.cmd spring-boot:run
```

### Terminal 2 — Frontend

```powershell
cd frontend
npm install
npm run dev
```

**Restart Vite after creating or changing `frontend/.env.local`**; `VITE_*` values are read at startup.

---

## 4. Environment files

Three local files are ignored by git and must never be committed:

| File | Contents |
| :--- | :--- |
| `backend/.env` | Server secrets: JWT, Gemini, Brevo, Google client secret |
| `frontend/.env.local` | Only `VITE_GOOGLE_CLIENT_ID` (public web client ID) |
| `android/local.properties` | SDK path, emulator/LAN API base URL, public Google client IDs |

`backend/.env.example` and `android/local.properties.example` contain placeholders only.

### 4.1 `backend/.env`

```env
PORT=5000
JWT_SECRET=
JWT_EXPIRES_HOURS=24
APP_TIMEZONE=Asia/Manila
SEED_DEMO=false

DB_URL=jdbc:h2:file:./data/internlog;AUTO_SERVER=TRUE
DB_USERNAME=sa
DB_PASSWORD=
JPA_DDL_AUTO=validate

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

| Variable | Purpose | Default / notes |
| :--- | :--- | :--- |
| `JWT_SECRET` | Signs session tokens and OAuth state | Required, strong unique secret (at least 32 characters) |
| `JWT_EXPIRES_HOURS` | Session lifetime | `24` |
| `DB_URL` | H2 JDBC URL | `jdbc:h2:file:./data/internlog;AUTO_SERVER=TRUE` |
| `DB_USERNAME` / `DB_PASSWORD` | H2 credentials | `sa` / empty locally |
| `JPA_DDL_AUTO` | Hibernate schema strategy | `validate`; use `create-drop` only for isolated synthetic databases |
| `GEMINI_API_KEY` | Gemini for journal polish and weekly summaries | Missing = clear 503, manual flow still works |
| `GEMINI_MODEL` | Gemini model id | `gemini-3.5-flash-lite` |
| `APP_TIMEZONE` | Week/day boundaries | `Asia/Manila` |
| `SEED_DEMO` | Seeds demo records | Off; explicitly isolated in-memory local-demo only |
| `BREVO_API_KEY` | Brevo transactional API key | Missing = 503, never throws |
| `BREVO_SENDER_EMAIL` | Verified Brevo sender | Required for live email |
| `BREVO_API_BASE_URL` | Brevo base URL | Tests point this at a local mock |
| `APP_BASE_URL` | Links inside reminder emails | `http://localhost:5173` |
| `ENABLE_REMINDERS` | Starts real reminder ticks | Keep `false` locally |
| `REMINDER_HOUR` | Local hour for the daily tick | `18` |
| `REMINDER_WEEKLY_DAY` | Weekly report check day | `Friday` |
| `GOOGLE_CLIENT_ID` / `_SECRET` | Web OAuth client | Needed for web Google sign-in |
| `GOOGLE_REDIRECT_URI` | Registered callback | Must match Google Console exactly |
| `GOOGLE_ANDROID_CLIENT_ID` | Android OAuth client | Gate for the Android Google button |
| `CORS_ORIGINS` | Browser origins allowed by CORS | Comma-separated; disallowed origins get 403 |
| `GLOBAL_RATE_LIMIT_MAX` | Requests per IP per 15 min on `/api` | Default `1200` |
| `AUTH_RATE_LIMIT_MAX` | Requests per IP per 15 min on `/api/auth` | Default `100` |

**Brevo free tier:** 300 emails/day. Automated tests use a local HTTP mock; keep live sends to explicit verification runs. `ENABLE_REMINDERS=false` means no scheduled sends.

**Google:** never put `GOOGLE_CLIENT_SECRET` in the frontend, `VITE_*`, or Android. The Android client only needs public IDs.

### 4.2 `frontend/.env.local`

```env
VITE_GOOGLE_CLIENT_ID=<public web client id>
```

Only this one value. It is baked into the Vite build and is public by design.

### 4.3 Google Cloud configuration

- Authorized redirect URI: `http://localhost:5173/auth/google/callback`
- Web OAuth client: used for the web code flow and as the Android Credential Manager `serverClientId`.
- Android OAuth client: package `com.internlog.app`, debug SHA-1 `7B:AB:AC:8D:B4:C8:9B:A0:E8:FC:E8:DF:9E:BF:F4:8E:A3:BD:08:D8`.
- Copy the public Android client ID into **both** `backend/.env` (`GOOGLE_ANDROID_CLIENT_ID`) and `android/local.properties` (`google.android.client.id`).

---

## 5. Gemini key

InternLog calls the **Google Gemini API** and requires a **Google AI Studio API key**.

> **Do not use an OpenCode Go key.** The InternLog backend does not read it.

1. Create a key: `https://aistudio.google.com/app/apikey`.
2. Put it in `backend/.env` as `GEMINI_API_KEY`.
3. Keep `GEMINI_MODEL=gemini-3.5-flash-lite` unless your project needs another supported model.
4. Restart the backend.

If the key is missing: journal polish and weekly summaries return a clear “not configured” message, and the manual writing/saving flow still works.

---

## 6. Android client

### 6.1 Local configuration

Copy `android/local.properties.example` to `android/local.properties` (ignored):

```properties
sdk.dir=C:/Users/<you>/AppData/Local/Android/Sdk
internlog.apiBaseUrl=http://10.0.2.2:5000/api
google.android.client.id=
google.android.serverClientId=<public web client id>
```

- `sdk.dir` is mandatory when `ANDROID_HOME` is unset.
- `internlog.apiBaseUrl` must end with `/api`. Use `http://10.0.2.2:5000/api` for the emulator; use your machine's LAN IP for a physical device.
- `google.android.serverClientId` is the public **web** client ID.
- `google.android.client.id` is the public **Android** client ID; leave blank until created.
- Cleartext HTTP is allowed only in the debug manifest (`src/debug/network_security_config.xml`); release has no cleartext permission.

### 6.2 Build, install, test

```powershell
cd android
.\gradlew.bat assembleDebug
.\gradlew.bat installDebug
.\gradlew.bat test
.\gradlew.bat connectedAndroidTest   # requires a booted emulator/device
```

Launch: `com.internlog.app/.MainActivity`.

### 6.3 Emulator

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\emulator\emulator.exe" -avd yt2mp3 -no-snapshot -gpu swiftshader_indirect
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" wait-for-device
```

The available AVD `yt2mp3` is API 36 (`android-36/default`, x86_64). The `default` image is AOSP and has **no Google Play Services**, so native Google Sign-In cannot complete there even with client IDs.

### 6.4 Release signing

Debug builds use the local debug keystore. Release builds are signed only when `android/keystore.properties` exists with all four values; copy `android/keystore.properties.example`. The file and any keystore are ignored by git. Release builds disable cleartext traffic and use a system-only trust config.

### 6.5 Android Google Sign-In gate

All three values are now verified/configured locally:

- `GOOGLE_ANDROID_CLIENT_ID` in `backend/.env` (verified 2026-12-07)
- `google.android.client.id` in `android/local.properties`
- `google.android.serverClientId` in `android/local.properties` (public web client ID)

The Android **Credential Manager flow is implemented** and was live-verified on a physical Galaxy S23 Ultra (Android 16, Play Services) with account reuse and password-login rejection.

A live check needs a Play-enabled device or emulator: the installed `android-36/default` image has no Google Play Services, so Credential Manager cannot complete there. On a USB-connected phone, set `internlog.apiBaseUrl=http://127.0.0.1:5000/api`, rebuild/install, then run `adb reverse tcp:5000 tcp:5000`. Email/password remains available as a fallback.

---

## 7. Tests and build

```powershell
cd backend
.\mvnw.cmd test
```

Backend: **17 tests** (JUnit 5, Spring Boot Test, MockMvc, MockWebServer): auth/security, CORS, logs, journals, reports/PDF, reminders, Google success/failure, Gemini failure. Tests use in-memory H2 and local HTTP mocks; no live key is needed.

```powershell
cd frontend
npm test
npm run build
```

Frontend: **3 timezone tests** and a successful Vite build.

```powershell
cd android
.\gradlew.bat test
.\gradlew.bat connectedAndroidTest
```

Android: **16 JVM tests** and **16 instrumented Compose tests**.

Hardening smoke checks:

```powershell
# CORS + pagination (after login)
Invoke-RestMethod -Uri "http://localhost:5000/api/logs?limit=2&page=1" -Headers @{ Authorization = "Bearer $TOKEN" }
```

Every integration test uses a local mock: Gemini HTTP server, Brevo HTTP server, and Google token/tokeninfo endpoints. No test calls a real provider.

---

## 8. Demo account

Demo seeding is disabled by default. For isolated demonstrations only, enable the local-demo profile, specify an in-memory H2 database and supply a new authorized demo password. Never reset or delete an existing database. See [P0/P1 migration guide](P0-P1-MIGRATION.md).
---

## 9. Manual reminder trigger

```powershell
# with a student JWT in $TOKEN
Invoke-RestMethod -Method Post -Uri http://localhost:5000/api/reminders/run `
  -Headers @{ Authorization = "Bearer $TOKEN" }
```

The trigger only checks the authenticated student and returns `enabled: false` when `ENABLE_REMINDERS` is not `true`.

---

## 10. Live vs mocked integrations

| Integration | Automated tests | Live verification |
| :--- | :--- | :--- |
| Gemini | Local mock HTTP server | One live weekly summary call succeeded (`gemini-3.5-flash-lite`, 534-char draft) |
| Brevo | Local mock HTTP server | One live email accepted (HTTP 201) |
| Google OAuth | Mock token/tokeninfo endpoints | Consent URL and callback errors verified; sign-in not completed (no Google session) |
| Android AI | Backend + local Gemini mock on port 5999 | Verified through the emulator |
| Android Google Sign-In | Backend audience tests + Compose button test | Live success on a physical Galaxy S23 Ultra (Android 16, Play Services) |
| Reminders | Mock Brevo, all states | Not triggered live; disabled locally |

---

## 11. Troubleshooting

### Port already in use

Stop the process using port `5000` or `5173`, then restart.

### `Cannot find module` or missing frontend packages

Run `npm install` in `frontend`. Backend dependencies are resolved by the Maven wrapper; run `.\mvnw.cmd test` or `.\mvnw.cmd spring-boot:run` from `backend`.

### Login fails

Confirm the backend is on `http://localhost:5000` and the frontend uses the default API URL.

### AI says it is not configured

Add a valid `GEMINI_API_KEY` to `backend/.env`, then restart the backend.

### Google button is missing on the web

`frontend/.env.local` must exist with `VITE_GOOGLE_CLIENT_ID`, and Vite must be restarted.

### Google sign-in redirects to an error

The redirect URI in Google Console must exactly match `GOOGLE_REDIRECT_URI`.

### Android app cannot reach the API

- Emulator: `http://10.0.2.2:5000/api`
- Physical device: machine LAN IP + `/api`
- Confirm the backend is running and the debug build is installed.

### API returns 429

You hit a rate limit. Wait for `Retry-After` seconds, or raise `GLOBAL_RATE_LIMIT_MAX` / `AUTH_RATE_LIMIT_MAX` locally.

### Browser reports a CORS error

Add the frontend origin to `CORS_ORIGINS` and restart the backend.

### Android PDF share does nothing

Save the summary first; the button is disabled until a saved report exists. Debug builds write to `cache/reports`.

### Android Gradle build cannot find the SDK

Set `sdk.dir` in `android/local.properties`.

---

## 12. Quick reference

| Service | URL |
| :--- | :--- |
| Frontend | `http://localhost:5173` |
| Backend API | `http://localhost:5000` |
| Health check | `http://localhost:5000/api/health` |
| Increment 4 report | `docs/Remaining-Features-Report.md` |
| Hardening report | `docs/InternLog-Lariosa-Vinzent-G01-Hardening.pdf` |
| Full project summary | `PROJECT_SUMMARY.md` |
