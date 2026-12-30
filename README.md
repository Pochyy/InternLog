# InternLog

**An internship journal and hours tracker for OJT students.**

InternLog replaces paper attendance logs and scattered notes with a shared web and Android workspace. Students can record training hours, follow their progress, document daily work, and prepare weekly reports.

Developed by **Vinzent Emmanuel M. Lariosa** for IT342 – Systems Integration and Architecture 1. This is an academic and portfolio project.

## Features

- **Attendance and progress:** time in/out, break deductions, attendance history, remaining hours, and estimated completion.
- **Daily journals:** record tasks, skills and challenges, search entries, and optionally polish editable drafts with Gemini.
- **Weekly reports:** combine attendance and journal records, review summaries, and export PDFs. Changes to source records require a review before export.
- **Account security:** hashed passwords, email verification, private recovery codes, JWT session revocation, and explicit Google account linking.
- **Reminders:** optional email reminders with persisted delivery states and bounded retries.
- **Two clients:** responsive React web interface and native Android application sharing the same REST API.

The project focuses on the registered student role; supervisor approvals and coordinator administration are outside its academic scope.

## Architecture

```mermaid
flowchart LR
    W[React web] -->|REST / JSON| A[Spring Boot API]
    M[Kotlin Android] -->|REST / JSON| A
    A --> S[Services and validation]
    S --> D[(H2 database)]
    S -. optional .-> G[Google OAuth]
    S -. optional .-> I[Gemini AI]
    S -. optional .-> E[Brevo email]
```

| Layer | Technology |
| --- | --- |
| Web | React, Vite, React Router |
| Android | Kotlin, Jetpack Compose, Retrofit |
| API | Java 17, Spring Boot, Spring Security, JPA |
| Database | H2, relational constraints and transactions |
| Optional integrations | Google OAuth, Gemini AI, Brevo email |
| Reports | OpenPDF |

The API checks authentication and record ownership independently of its clients. AI suggestions are editable drafts, not automatically saved entries.

## Repository guide

```text
InternLog/
|-- android/       Native Android application and JVM tests
|-- backend/       Spring Boot REST API, migrations and tests
|-- frontend/      React web application and JavaScript tests
|-- docs/          Local setup and migration guidance
|-- .gitignore
|-- README.md
`-- run.ps1        Legacy Windows launcher (see setup cautions)
```

- [Running locally](docs/RUNNING.md) – prerequisites, isolated demonstration and optional integrations.
- [Migration and recovery guide](docs/P0-P1-MIGRATION.md) – database upgrade, account verification, backup and rollback.
- [Backend migration SQL](backend/migrations/001-p0-p1-h2.sql) – manual, additive migration; not applied on startup.
- [Example backend configuration](backend/.env.example) – placeholders for local configuration.

## Try a safe local demo

For the web application and backend, use Java 17, Node.js 18+, and npm. The project includes Maven and Gradle wrappers. Android development also requires SDK platform 36 and installed build-tools.

Follow the [local demo instructions](docs/RUNNING.md#safe-local-demo-recommended-for-evaluation). The demo uses a fresh in-memory database and the fictional student `student.demo@example.invalid`; you choose the local password. It works without Google, Gemini, or Brevo accounts and discards data when the backend stops.

**Do not start the updated backend against an existing database before reviewing the migration guide and making an authorized backup.** The application validates the schema by default rather than automatically upgrading it.

## Verification

Run from the respective module directories:

| Module | Command | Latest local verification |
| --- | --- | --- |
| Backend | `./mvnw.cmd verify` (Windows) or `./mvnw verify` (Unix) | 31 tests passed, including synthetic migration/rollback |
| Web | `npm ci`, `npm test`, `npm run build` | 8 tests passed; production bundle built |
| Android | `./gradlew.bat :app:compileDebugKotlin :app:testDebugUnitTest` (Windows) | Debug compilation verified; 18 JVM tests passed |

The verified counts include opt-in web and Android client contract checks against a disposable local backend. Follow the [contract test instructions](docs/RUNNING.md#optional-isolated-client-contract-checks) to run these; they skip without isolated demo variables. Real-device UI testing and live-provider delivery are not covered by these results.

## Project status

InternLog is maintained as an academic and portfolio project, not a production service. The local demo does not need external credentials. Before introducing real users, review the legacy-account verification policy, verify live OAuth and email delivery, configure monitored backups, secure hosting and rate controls, and complete a privacy and deployment review.

Never commit real API keys, passwords, signing keys, local database files or student records.
