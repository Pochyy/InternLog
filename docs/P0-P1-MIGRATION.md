# P0/P1 safety and migration runbook

## Scope and data protection

The approved change set is source code plus tests. No existing database or provider configuration was used by the test run. **Do not point the new application at the existing dummy database until its owner separately approves a migration.** Do not use the old reset/delete-database procedure. Leave `docs/final-submission/`, ignored configuration, and data directories alone.

Default startup now requires a strong unique JWT secret and validates the schema. An existing `.env` can override defaults; inspect configuration with the operator before startup. Rotate the old JWT signing secret before any authorized upgrade. No old secret should be retained as a fallback. Credentials and provider keys are not part of the repository.

## Isolated academic demonstrations and test email

Only in a newly created isolated environment: set `DB_URL` to a distinct H2 in-memory URL, `JPA_DDL_AUTO=create-drop`, `ENABLE_REMINDERS=false`, and supply an operator-authorized JWT secret. Explicit demo seeding requires the `local-demo` profile, `SEED_DEMO=true`, and an operator-authorized `DEMO_PASSWORD`; the application refuses seeding against a file-backed DB. Use no real student details. This configuration is ephemeral, not a migration procedure.

Automated tests capture the post-commit account mail event in memory. No real email is sent; no raw recovery codes are returned by the API. An interactive verification demo requires a separately authorized local email mock or valid private email service; configuring external credentials is not included in this change. Verification uses a code pasted from the mailbox rather than exposing a URL with a secret in the query string.

## Account migration

Legacy password_state/email_verified fields are nullable. Null password state means UNKNOWN; null verification means unverified. Do not infer Google-only status from the hash or mark all legacy accounts verified. New password registrations use ENABLED but require email confirmation; new Google registrations use DISABLED and require email confirmation. Existing passwords and Google identifiers remain untouched.

A successful legacy password sign-in proves the password, then a restricted JWT permits only me/logout/verification/resend/email replacement. A successful sign-in with the exact linked Google identifier also permits verification. No matching-email auto-link. A verified account can link Google only after recent authentication and separate Google verification. Explicit password enrollment after recent linked Google authentication and verified email is supported; unknown legacy credentials are not changed automatically. Email replacement requires recent authentication, verification of the new address, a uniqueness check and session revocation. If credentials and email are inaccessible or ownership is disputed, use an authorized manual recovery review; do not delete/merge accounts. The actual verification transition policy for hypothetical future real users has not been decided.

A recovery request always has a generic response. Eligibility requires ENABLED and a verified address. Codes are hashed, purpose/address/user-bound, expire after 15 minutes, are single-use, and are throttled per account/purpose (one minute), with the existing IP auth limiter. Mail is dispatched after commit via a bounded in-memory queue. Failed/uncertain mail attempts require a new request; no raw codes are persisted for retry. Verification and recovery do not depend on scheduled reminders.

## Authorized existing-database migration checklist (not executed)

1. Obtain separate approval; identify actual engine/path and stop all writers and scheduler.
2. Back up the closed H2 database (or use the intended engine's supported consistent backup), secure config and separately copy any untracked project documents. Keep all backups private. Verify the backup by restoring to a *different* path and compare IDs, relationships, counts and contents.
3. Rehearse `backend/migrations/001-p0-p1-h2.sql` on an isolated copy. The script adds nullable fields, invalidates old purposeless recovery codes, and marks old pending deliveries uncertain. It does not overwrite existing password hashes, email, Google ID, attendance, journal or report history. Test reapplication. Do not use Hibernate create/create-drop against an existing DB.
4. When separately authorized, apply the script while offline, rotate JWT secret, set `SEED_DEMO=false`, `JPA_DDL_AUTO=validate`, and keep reminders disabled. Check users/ownership and old sessions, report fingerprints, and notification states before accepting traffic.
5. If failure before traffic, keep offline and restore the verified backup to a separate path; restore safe configuration and invalidate unsafe tokens/sessions again before any use. Reconcile reminder attempts. If writes occurred after cutover, retain newer data and reconcile rather than overwriting it with the old backup. Never reopen an insecure old API publicly.
6. Old reports have no source fingerprint and require an explicit review/resave before export. The clients send the displayed source revision when saving. No automatic AI regeneration.

The synthetic migration rehearsal uses a minimal legacy H2 schema, checks preservation of example IDs/values, runs SQL twice, and restores the pre-migration backup to another file. It does not certify an actual database migration or a full production rollback.

## Reminders

A user/type/date unique record is claimed within a short user-locked transaction. Email is sent outside it. Accepted means provider acceptance, not inbox delivery. A confirmed rate-limit rejection may retry after 15 and 45 minutes (maximum two automatic retries); recheck eligibility, global enablement and verified email before scanning. Other 5xx/network/timeout or expired claims are uncertain and not resent automatically; permanent or configuration rejection is failed. Old pending rows are uncertain and old sent rows are terminal. Matching dates remain stable. Manual endpoint does not bypass the claim. Actual provider idempotency, rate-limit headers and delivery semantics require verification before enabling public reminders. There is no per-user opt-out in the current academic scope.

## Verification

Run standard Maven and Gradle checks only with authorized, available dependencies and isolated configs. Do not download software/dependencies without permission. Backend tests use in-memory H2, mock providers and synthetic accounts. Android needs Gradle 8.14.3, AGP 8.13.2, Java 17, SDK 36. Native Google Sign-In requires a Play-enabled device and authorized provider credentials. Frontend: `npm test` and `npm run build` with installed dependencies.

Production release remains separate: HTTPS, secure session storage/CSRF, robust password policy, provider-grade Google token validation, actual database backup/restore, privacy/AI processing review, verified email delivery, opt-out for reminders, monitoring, signed Android release and full end-to-end tests.
