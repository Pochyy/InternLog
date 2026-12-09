# InternLog Hardening Report

**Date:** December 9, 2026  
**Branches:** `hardening/spring-boot-foundation` (PR #7), `hardening/frontend-resilience` (PR #8), `test/core-feature-tests` (PR #9) → `develop` → release PR #10 to `main`  
**Scope:** the Spring Boot migration plus the resilience, validation, transaction, pagination, and release-hardening work requested for this submission.

---

## 1. Items and Implementation

| # | Item | Implementation |
| :--- | :--- | :--- |
| 1 | Spring Boot migration | Express/sql.js replaced by Spring Boot 3.5.16, Spring MVC, Spring Security, Spring Data JPA/H2, Bean Validation, Maven wrapper |
| 2 | Request validation and API envelope | Jakarta Bean Validation on DTO records; service-level business rules; `GlobalExceptionHandler`; every response uses `{success, message, data}` |
| 3 | Database constraints and transactions | JPA entities with unique/not-null/length constraints; `@Transactional` on auth, profile, log, journal, and report writes; H2 file database |
| 4 | Spring Security JWT | Stateless `JwtAuthFilter`; revoked-token blocklist; expiry and `token_version` checks; `/api/**` authenticated; student role enforced |
| 5 | CORS and rate limits | `CORS_ORIGINS` allowlist through Spring MVC CORS; disallowed origins receive `403` with no allow header; per-IP fixed-window filters for `/api` and `/api/auth` |
| 6 | Pagination | `page`/`limit` on `GET /logs`, `GET /journals`, `GET /reports/weeks`; bounded page size; `pagination` metadata; web and Android load-more |
| 7 | Scheduler locking | Atomic database row (`scheduler_locks`) with expiry; reminder batches are exclusive and recover after failure/expiry; scheduler disabled unless `ENABLE_REMINDERS=true` |
| 8 | Frontend resilience | Unknown routes render `NotFound`; authenticated `401` clears the token and redirects to `/login` |
| 9 | Android release hardening | Optional signing from ignored `android/keystore.properties`; release disables cleartext and uses a system-only trust config |
| 10 | Automated tests | 17 JUnit 5/Spring Boot Test/MockMvc tests, 3 frontend tests, 16 Android JVM tests, 16 instrumented Compose tests |

---

## 2. Schema Changes

- JPA-managed schema in H2 (`backend/data/internlog.*`); `JPA_DDL_AUTO=update` locally.
- `users.token_version INTEGER NOT NULL DEFAULT 0`; password changes/resets increment it.
- `revoked_tokens.expires_at TIMESTAMP`; logout stores the JWT expiry.
- `scheduler_locks(lock_name PRIMARY KEY, expires_at)` for reminder coordination.
- Existing unique constraints retained: one profile per user, one log per user/date, one report per user/week, one notification per user/date/type.
- Foreign keys use database-level `ON DELETE CASCADE` where owned rows are removed.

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
- Rate-limited responses return `429` with `Retry-After`.
- Unknown routes return `404` JSON; unexpected failures return `500` JSON without a stack trace.
- Validation errors return `400` with field details.

### Clients

- Web `/time-logs` and `/journals` request 50 rows and show **Load More** while `has_more` is true.
- Android time logs and journals append the next page through `loadMore()`.
- Report weeks remain on the default 100 (bounded by the OJT period).
- Web unknown routes show a 404 page instead of silently redirecting.
- Web authenticated 401s clear the session and redirect to login.

### Android release

- Debug still allows cleartext for the local emulator/phone backend.
- Release sets `android:usesCleartextTraffic="false"` and `networkSecurityConfig="@xml/network_security_config"` with system trust anchors only.
- Release signing is used only when all four `keystore.properties` values exist; otherwise the release APK is unsigned.

---

## 4. Verification

| Check | Result |
| :--- | :--- |
| Backend suite (`mvnw.cmd test`) | **17 pass / 0 fail** |
| Frontend suite | **3 pass** |
| Frontend build | Success |
| Android JVM | **16 pass** |
| Android instrumented (Galaxy S23 Ultra, API 36) | **16 pass** |
| Release build | `assembleRelease` succeeds; merged manifest contains `usesCleartextTraffic="false"` and the release network config |
| CORS smoke | allowed origin echoed; disallowed origin `403` with no allow header |
| Pagination smoke | logs `page=2&limit=2` → 2 rows; journals `limit=1` → 1 row; weeks `limit=2` → 2 rows |
| Auth smoke | demo login, `/auth/me`, logout revocation |
| External failure | Gemini 500 → controlled `502`; Google tokeninfo 500 → controlled `401`; Brevo failure does not abort the reminder loop |

Backend test files:

1. `AuthSecurityTest` — registration, validation, login, unauthenticated access, CORS.
2. `LogJournalTest` — logs, summary, journals, AI mock, ownership isolation.
3. `ReportPdfTest` — weeks, detail, summary, save, update, PDF.
4. `ReminderFailureTest` — Brevo failure is caught and logged.
5. `ExternalFailureTest` — Gemini and Google upstream failures are controlled.
6. `GoogleAuthTest` — Google tokeninfo success creates a session and `/auth/me` works.

---

## 5. Residual Risks

- **Single-database deployment:** H2 file storage is appropriate for this single-instance academic deployment. Horizontal scaling requires a shared database server.
- **Rate limits are per process:** counters are in-memory and reset on restart; multiple instances do not share limits.
- **Release signing:** production release builds require `android/keystore.properties` and a real keystore; none is committed. The release APK is unsigned until configured.
- **Pagination defaults:** clients load more on demand; report weeks default to 100 and would need client paging beyond roughly two years of OJT.
- **Cleartext:** only the debug variant permits HTTP; a release build pointed at an HTTP API will fail to connect by design.
- **Live external checks:** automated tests use mocks. Live Gemini, Brevo, and Google checks depend on valid credentials and, for web Google, a completed Google consent session.

---

## 6. Environment

Key backend variables in `backend/.env.example`:

```env
JWT_SECRET=replace-with-a-local-secret
JWT_EXPIRES_HOURS=24
DB_URL=jdbc:h2:file:./data/internlog;AUTO_SERVER=TRUE
DB_USERNAME=sa
DB_PASSWORD=
JPA_DDL_AUTO=update
CORS_ORIGINS=http://localhost:5173,http://127.0.0.1:5173
GLOBAL_RATE_LIMIT_MAX=1200
AUTH_RATE_LIMIT_MAX=100
ENABLE_REMINDERS=false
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
- The student-only role and Increment 1–4 feature scope are unchanged.
