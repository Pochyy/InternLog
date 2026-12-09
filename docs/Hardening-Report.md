# InternLog Hardening Report

**Date:** December 7, 2026  
**Branch:** `feature/hardening` → merged into `develop`, then `main`; release tag `increment-4-submission`  
**Scope:** the seven hardening items previously deferred by the Increment 4 plan.

---

## 1. Items and Implementation

| # | Item | Implementation |
| :--- | :--- | :--- |
| 1 | CORS origin restriction | `CORS_ORIGINS` allowlist in `backend/src/server.js`; requests without `Origin` still work; disallowed browser origins receive no CORS headers |
| 2 | `sql.js` transactions/persistence | `transaction()` helper with `BEGIN`/`COMMIT`/`ROLLBACK`; persistence deferred to commit; atomic temp-file rename with a direct-write fallback; log/profile/auth multi-writes wrapped |
| 3 | Pagination | `page`/`limit` on `GET /logs`, `GET /journals`, `GET /reports/weeks`; `pagination` metadata (`total`, `total_pages`, `has_more`); web and Android load-more |
| 4 | Token-version revocation + cleanup | `users.token_version` migration and JWT claim; password change/reset increments it; `revoked_tokens.expires_at`; cleanup at startup and every 6 hours |
| 5 | General rate limiting | Per-IP fixed-window middlewares: `GLOBAL_RATE_LIMIT_MAX` (default 1200/15 min) and `AUTH_RATE_LIMIT_MAX` (default 100/15 min); `429` with `Retry-After` |
| 6 | Android release hardening | Optional release signing from ignored `android/keystore.properties`; release manifest sets `usesCleartextTraffic=false` and a system-only network config; `keystore.properties.example` |
| 7 | Scheduler locking | Atomic filesystem lock per reminder date (`schedulerLockService`); lock kept for 2 hours after success, released after failure; expired locks cleaned |

---

## 2. Schema Changes

- `users.token_version INTEGER NOT NULL DEFAULT 0` (fresh schema + `ALTER TABLE` migration).
- `revoked_tokens.expires_at TEXT` (fresh schema + migration); logout stores the JWT expiry.
- No table for scheduler locks: `sql.js` gives each process its own in-memory copy, so a DB row cannot coordinate processes. The scheduler uses an atomic lock file next to `DB_PATH`.

---

## 3. Behavior Changes

### API

- `GET /logs?page=&limit=` returns `logs`, `summary`, `filtered_hours`, and `pagination`.
- `GET /journals?page=&limit=` returns `journals` and `pagination`.
- `GET /reports/weeks?page=&limit=` returns `weeks`, `current_week_start`, and `pagination`.
- Invalid `page`/`limit` returns `400` with a specific message.
- Default page size: 50 for logs/journals, 100 for report weeks; maximum: 200.
- Password changes and resets invalidate all prior JWTs, including other devices.
- Logout stores the token expiry for cleanup.
- API responses carry `X-RateLimit-Limit`, `X-RateLimit-Remaining`, `X-RateLimit-Reset`.

### Clients

- Web `/time-logs` and `/journals` request 50 rows and show **Load More** while `has_more` is true.
- Android time logs and journals append the next page through `loadMore()`.
- Report weeks remain on the default 100 (bounded by the OJT period).

### Android release

- Debug still allows cleartext for the local emulator/phone backend.
- Release sets `android:usesCleartextTraffic="false"` and `networkSecurityConfig="@xml/network_security_config"` with system trust anchors only.
- Release signing is used only when all four `keystore.properties` values exist; otherwise the release APK is unsigned.

---

## 4. Verification

| Check | Result |
| :--- | :--- |
| Backend suite (`npm test`) | **80 pass / 0 fail** |
| Frontend suite | **3 pass** |
| Frontend build | Success |
| Android JVM | **16 pass** |
| Android instrumented (Galaxy S23 Ultra, API 36) | **16 pass** |
| Release build | `assembleRelease` succeeds; merged manifest contains `usesCleartextTraffic="false"` and the release network config |
| CORS smoke | allowed origin echoed; disallowed origin has no header |
| Pagination smoke | logs `page=2&limit=2` → 2 rows, total 15; journals `limit=1` → 1 row, total 4; weeks `limit=2` → 2 rows, total 6 |

New backend tests (`tests/hardening.test.js`):

1. CORS allow/deny behavior.
2. Auth rate limiting returns `429` after the configured limit.
3. Password change invalidates older tokens and accepts the rotated one.
4. Password reset invalidates all active sessions.
5. Expired revoked tokens are pruned; live ones retained.
6. Transactions roll back together and commit together.
7. Scheduler lock is exclusive and recoverable after expiry.
8. Logs/journals/report-week pagination metadata and invalid limits.

---

## 5. Residual Risks

- **Single-writer database:** `sql.js` loads the database into memory and rewrites the file. The scheduler lock prevents duplicate reminder batches on one host, but running multiple API instances against the same database file is not supported. A shared database server is required for horizontal scaling.
- **Rate limits are per process:** counters are in-memory and reset on restart; multiple instances do not share limits.
- **Release signing:** production release builds require `android/keystore.properties` and a real keystore; none is committed. The release APK is unsigned until configured.
- **Pagination defaults:** clients load more on demand; report weeks default to 100 and would need client paging beyond roughly two years of OJT.
- **Cleartext:** only the debug variant permits HTTP; a release build pointed at an HTTP API will fail to connect by design.

---

## 6. Environment

New variables in `backend/.env.example`:

```env
CORS_ORIGINS=http://localhost:5173,http://127.0.0.1:5173
GLOBAL_RATE_LIMIT_MAX=1200
AUTH_RATE_LIMIT_MAX=100
TRUST_PROXY=false
SCHEDULER_LOCK_TTL_MINUTES=120
```

Android release signing (ignored file):

```properties
storeFile=release.keystore
storePassword=change-me
keyAlias=internlog
keyPassword=change-me
```

---

## 7. Not Changed

- No migration to a shared database server.
- No distributed rate limiter.
- No release keystore was generated or committed.
- `main` carries the hardening merge and is tagged `increment-4-submission`; `develop` is synced with `main`.
