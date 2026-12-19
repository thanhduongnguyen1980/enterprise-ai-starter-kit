# Active Session Handoff (`docs/SESSION_HANDOFF.md`)

> **Single Session State SSOT** — Keep ≤ 100 lines. Archive obsolete snapshots instead of creating parallel handoff files.

- **Project:** Treasury FX Engine (`TFX`) — Base Package `com.enterprise.tfx` (`project-profile.yaml`)
- **Last Updated:** `2026-12-19`
- **Active Branch:** `feat/audit-remediation` (at `98f090f`, plus uncommitted **Wave 3A** edits; `feat/audit-remediation` is ahead 1 / behind 4 vs `main` at `7e4a0eb` which includes `cec7178` `.gitignore` `frontend/target/`).
- **Current Stage (`[CURRENT]`):** Phases 1–4 + **Wave 2B Complete (`V1..V13`)** + **Wave 3A Complete (Scheduled Idempotency Purge & Outbox Relay)**:
  - **Wave 3A Scheduled Workers (`common/config`, `common/idempotency`, `common/outbox` — 0 new deps, 0 new Flyway migrations):**
    - `SchedulingConfig` (`tfx.scheduling.enabled`, `true` runtime / `false` in `backend/src/test/resources/application.yml`).
    - `IdempotencyPurgeJob` + `IdempotencyPurgeProperties` + batched `deleteExpiredRecordsBatch` (default `enabled=true`, independent short tx per batch, `maxBatchesPerRun`, MDC `traceId`, Micrometer `tfx.idempotency.purge.*` bounded tags).
    - `OutboxRelayJob` + `OutboxRelayService` + `OutboxRelayProperties` + `OutboxEventPublisher` / `LoggingOutboxEventPublisher` + `OutboxEventMessage` + `claimPendingBatch` (`FOR UPDATE SKIP LOCKED`, `PUBLISH` or `ARCHIVE`→`ARCHIVED_MVP`, exponential backoff capped at `maxBackoff` → `FAILED`, `className`-only `last_error`, MDC `traceId` restore, Micrometer `tfx.outbox.relay.*` bounded tags). `tfx.outbox.relay.enabled` defaults to **`false`** per `ADR-0005`.
  - **Wave 2B Pre-Trade Limit Engine & Hardening (`V10`, `V12`, `V13`, committed at `98f090f`):**
    - `V10__init_limits.sql` (applied baseline), `V11__add_query_indexes.sql`, `V12__harden_limits_schema.sql` (drop cross-module FKs, append-only triggers on `limit_breach_events`, `tfx_app` grants), `V13__init_limit_management_rbac.sql` (`LIMIT_READ`, `LIMIT_UPDATE` — `LIMIT_UPDATE` granted to `MO_RISK` only; 28 active permissions in `PermissionCatalog`).
    - 4-layer `limit/` module (`api/`, `application/`, `domain/`, `infrastructure/` + `PreTradeLimitPort`) enforced by `ArchitectureBoundaryTest` (10/10): `GET/POST /api/v1/limits`, `GET/PATCH /api/v1/limits/{limitId}`, `GET /api/v1/limits/utilizations`, `GET /api/v1/limits/breach-events`.
    - Zero N+1 via `ReferenceDataQueryService.getCounterpartySpecsByIds(...)` + `LimitUtilizationRepository.findByCounterpartyIdInAndStatusIn(...)`.
    - Frontend `frontend/src/features/limits/` (`LimitsPanel`, `LimitConfigModal`, `limitsApi`, `types`) wired into `/limits` route & navigation rail using Fluent 2 + Tailwind v4 coexistence & string-only `BigDecimal` formatting/validation.
  - **Tech Debt & Quality Hardening Completed (`98f090f`):**
    - `AuthService.login()` refactored to run BCrypt verification & `auditLogger.publishIndependent(...)` **outside** the `PESSIMISTIC_WRITE` transaction.
    - Fixed ESLint warning in `useReferenceData.ts`; removed duplicate `hasAuthority` lookups in `AppRoutes.tsx`.
    - Added `LimitSchemaPostgresIntegrationTest` (`@Testcontainers(disabledWithoutDocker = true)`), `CounterpartyLimitCommandServiceTest`, `CounterpartyLimitControllerTest`, `LimitsPanel.test.tsx`, `formatUtcDate.test.ts`, and `authEpoch` test in `client.test.ts`.
  - **Docs Sync Completed:** `ADR-0005` (Wave 3A addendum), `architecture/INDEX.md`, `module-dependency-matrix.md`, `operations/INDEX.md`, `local-manual-test-guide.md` (`TC-23`), `rbac-security-governance.md`, `rbac-permission-catalog.md`, `openapi/tfx-v1.yaml` → `frontend/src/api/generated/tfx-v1.d.ts`.

- **Verification Status (Exact Commands Executed `2026-12-19`):**
  - `.\mvnw.cmd -B -o -pl backend test "-Dtest=ArchitectureBoundaryTest,RepositoryJpqlContractTest,IdempotencyServiceTest,IdempotencyPurgeJobTest,OutboxEventWriterTest,OutboxRelayServiceTest,OutboxRelayJobTest"` → `BUILD SUCCESS` (`Tests run: 32, Failures: 0, Errors: 0, Skipped: 0`).
  - `.\mvnw.cmd -B -o -pl backend test` → `BUILD SUCCESS` (`Tests run: 151, Failures: 0, Errors: 0, Skipped: 1`; skipped = `LimitSchemaPostgresIntegrationTest` because Docker was not running).
  - `npm --prefix frontend run test` → Exit `0` (`Test Files: 16 passed (16), Tests: 45 passed (45)` in 38.69s).
  - Prior Wave 2B (`98f090f`) checks: `generate:openapi` Exit `0`, `typecheck` Exit `0`, `lint` Exit `0` (0 warnings), `build` Exit `0`.

- **Not Executed / Open Risks (Honest Carry-Over):**
  - **Live Neon DB (`V11..V13`, `tfx_app` `OD-14`) & Wave 3A Runtime Smoke Test:** Not executed in sandbox (no network). Run `.\run-test.cmd` locally to apply `V11..V13`, verify `TC-16..TC-23`, and inspect `/actuator/prometheus` for `tfx_idempotency_purge_*`.
  - **Docker Testcontainers IT:** `LimitSchemaPostgresIntegrationTest` auto-skipped (Docker unavailable); native SQL `FOR UPDATE SKIP LOCKED` & `deleteExpiredRecordsBatch` not yet run against live PostgreSQL 16.
  - **Wave 3A Remote Broker Upgrade:** Before wiring a remote HTTP/Kafka `OutboxEventPublisher`, add a forward-only Flyway migration (`V14+`) for two-phase lease (`lease_until_utc` / `PROCESSING`) so DB row locks are never held across remote I/O.
  - **CI Hardening (Requires Network):** `spotbugs-maven-plugin:4.8.6.0` not cached offline; `<failOnError>false</failOnError>`, `continue-on-error: true`, and unpinned `Dependency-Check_Action@main` remain open.
  - **Pre-Staging / Post-MVP:** KMS RSA keys (`RSK-02`), RBAC Model 2 Maker-Checker (`ADR-0007`), `OD-08` (NFR targets), `OD-09` (SSO/OIDC).

- **Next Recommended Stage (`[TARGET]`):**
  1. Run `.\run-test.cmd` locally to verify `V11..V13` + `TC-16..TC-23` + Wave 3A startup/metrics against Neon DB.
  2. Review & commit Wave 3A on `feat/audit-remediation` (and merge `main` to pick up `cec7178`).
  3. **Wave 3B:** Contract-First BRD/ADR/OpenAPI design for Settlement / SSI / ISO 20022 (and `V14` two-phase outbox lease if introducing remote broker).
