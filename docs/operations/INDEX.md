# Operations & CI/CD Index (`docs/operations/`)

> Consult when configuring health probes, alerts, deployment pipelines, backups, or incident runbooks.

- **Operational Runbook Template:** [runbook-template.md](./runbook-template.md)
- **Local Sequential Active Test Guide (`[CURRENT]`):** [local-manual-test-guide.md](./local-manual-test-guide.md) & interactive runner [scripts/run-active-test.ps1](../../scripts/run-active-test.ps1)
- **Unified Maven Workspace (`[CURRENT]`):** Root [pom.xml](../../pom.xml) + [mvnw.cmd](../../mvnw.cmd) / [mvnw](../../mvnw) orchestrating [backend/pom.xml](../../backend/pom.xml) and [frontend/pom.xml](../../frontend/pom.xml) sequentially (`-Xmx2g` via `.mvn/jvm.config`).
- **Session Handover & Local Setup:** [../SESSION_HANDOFF.md](../SESSION_HANDOFF.md)
- **CI/CD Workflows (`[CURRENT]`):**
  - [.github/workflows/ci.yml](../../.github/workflows/ci.yml) — PR/push verification for Backend (Java 17 / Maven, `-Xmx2g`, OWASP Dependency Check SCA, CodeQL SAST, SpotBugs) and Frontend (Node 20 / `npm ci` / `npm audit` / CodeQL SAST / OpenAPI drift check / typecheck / lint / Vitest / production build).
  - [.github/workflows/backend-ci-cd.yml](../../.github/workflows/backend-ci-cd.yml) — Backend `clean verify` and Render deploy hook trigger (`main` / `workflow_dispatch`).
  - [.github/workflows/frontend-ci-cd.yml](../../.github/workflows/frontend-ci-cd.yml) — Frontend typecheck, lint, unit tests, production build, and Vercel deploy hook trigger (`main` / `workflow_dispatch`).

## Environment & Runtime Configuration (`[CURRENT]`)
- **Database (Cloud Neon PostgreSQL):** Configured via environment variables injected from gitignored `.env` (auto-imported by Spring Boot via `spring.config.import: optional:file:.env[.properties],optional:file:../.env[.properties]`). See [.env.example](../../.env.example).
  - `TFX_DB_URL` — PostgreSQL JDBC URL with `sslmode=require&channelBinding=require` (camelCase `channelBinding` required by pgjdbc).
  - `TFX_DB_USERNAME` — Database role (never commit credentials).
  - `TFX_DB_PASSWORD` — Injected strictly via `.env` locally or Secret Manager in CI/Production.
  - `TFX_FLYWAY_URL` / `TFX_FLYWAY_USERNAME` / `TFX_FLYWAY_PASSWORD` — Direct endpoint & owner role for Flyway migrations (`V1..V13`).
- **Backend Technical Guardrails (`backend/pom.xml`, `application.yml`):**
  - Spring Boot `3.4.5` on Java `17`, Maven Surefire configured with `-Xmx1g -javaagent:${net.bytebuddy:byte-buddy-agent:jar}` (JEP 451 compliant, prevents Windows sandbox dynamic-attach pipe hangs).
  - `spring.mvc.problemdetails.enabled: false` + `@Order(Ordered.HIGHEST_PRECEDENCE)` on `GlobalExceptionHandler` so all errors emit canonical RFC 7807 payloads with `errorCode` and `traceId`.
  - Native Spring Boot 3.4 structured ECS JSON logging (`logging.structured.format.console: ecs`) + `/actuator/health/liveness`, `/actuator/health/readiness`, `/actuator/prometheus`.
- **Feature Flags:** `tfx.features.limit-check.enabled=true` (Wave 2B uses `DatabasePreTradeLimitAdapter` with pessimistic locking and independent breach audit writer; set to `false` to fall back to `NoOpPreTradeLimitAdapter` returning `SKIPPED_MVP`).
