# Running InternLog

This is the quick runbook for the InternLog web app and API.

---

## 1. Prerequisites

- **Node.js 18 or newer**
- **npm 9 or newer**

Check:

```powershell
node --version
npm --version
```

---

## 2. One-command Windows launcher

From the repository root:

```powershell
.\run.ps1
```

If PowerShell blocks the script:

```powershell
powershell -ExecutionPolicy Bypass -File .\run.ps1
```

The launcher:

- installs backend/frontend dependencies if `node_modules` is missing,
- creates `backend/.env` from `backend/.env.example` if it does not exist,
- starts the backend and frontend in separate PowerShell windows.

URLs:

- Frontend: `http://localhost:5173`
- Backend health check: `http://localhost:5000/api/health`

---

## 3. Manual start (two terminals)

### Terminal 1 — Backend

```powershell
cd backend
npm install
Copy-Item .env.example .env   # first time only
npm start
```

The API runs at `http://localhost:5000`.

### Terminal 2 — Frontend

```powershell
cd frontend
npm install
npm run dev
```

The web app runs at `http://localhost:5173`.

---

## 4. `backend/.env` configuration

Create `backend/.env` by copying `backend/.env.example`:

```env
PORT=5000
JWT_SECRET=replace-with-a-local-secret
JWT_EXPIRES_IN=24h
GEMINI_API_KEY=
GEMINI_MODEL=gemini-1.5-flash
APP_TIMEZONE=Asia/Manila
SEED_DEMO=true
```

Notes:

- Replace `JWT_SECRET` with any long local secret.
- Keep `APP_TIMEZONE=Asia/Manila`.
- `SEED_DEMO=true` creates the demo student, 15 demo time logs, and 3 demo journal entries on a fresh database.
- `backend/.env` is ignored by git and must never be committed.

---

## 5. AI key: important distinction

InternLog's AI journal polishing calls the **Google Gemini API**. It requires a **Google AI Studio Gemini API key**.

> **Do not use your OpenCode Go key for this feature.**
> OpenCode Go is the provider for the coding agent, not a Google Gemini API key. The InternLog backend does not read an OpenCode Go key.

### Where to get the key

Create a Gemini API key in Google AI Studio:

```text
https://aistudio.google.com/app/apikey
```

### Where to insert it

Open `backend/.env` and set:

```env
GEMINI_API_KEY=your_google_ai_studio_key_here
GEMINI_MODEL=gemini-1.5-flash
```

If your Google project does not have `gemini-1.5-flash` available, change `GEMINI_MODEL` to a currently supported Gemini model.

### After adding the key

1. Save `backend/.env`.
2. Restart the backend.
3. Open **Journal** in the app.
4. Write at least 10 characters of raw notes.
5. Click **Enhance with AI**.

If the key is missing or invalid:

- the rest of the journal feature still works,
- the AI request returns a clear error,
- no journal content is saved automatically.

### Security

- Never put the Gemini key in the frontend or in any `VITE_*` variable.
- Never commit `backend/.env`.
- Do not paste the key into chat or screenshots.
- If a key is accidentally exposed, revoke it in Google AI Studio and create a new one.

---

## 6. Tests and build

```powershell
cd backend
npm test
```

```powershell
cd frontend
npm test
npm run build
```

Expected:

- Backend: **44 tests passing**
- Frontend: **3 timezone tests passing**
- Vite production build succeeds

---

## 7. Demo account

- **Email:** `student.demo@internlog.edu.ph`
- **Password:** `InternLog2026!`
- **Role:** Registered OJT Student (`student`)

The demo account is seeded idempotently when a fresh database is created.

---

## 8. Troubleshooting

### Port already in use

Stop the process using port `5000` or `5173`, then restart.

### `Cannot find module` or missing packages

Run `npm install` inside `backend` and `frontend`.

### Backend starts but login fails

Check that the backend is running on `http://localhost:5000` and the frontend is using the default API URL.

### AI says it is not configured

Add a valid Google AI Studio key to `backend/.env` as `GEMINI_API_KEY`, then restart the backend.

### Reset the local database

Stop the backend, delete `backend/data/internlog.db`, and start the backend again. The schema and demo data will be recreated.

---

## 9. Quick reference

| Service | URL |
| :--- | :--- |
| Frontend | `http://localhost:5173` |
| Backend API | `http://localhost:5000` |
| Health check | `http://localhost:5000/api/health` |
| Completion report | `docs/Increment-3-Completion-Report.pdf` |
| Full project summary | `PROJECT_SUMMARY.md` |
