# Active Session Handoff (`docs/SESSION_HANDOFF.md`)

> **Single Session State SSOT** — Keep ≤ 100 lines. Archive obsolete snapshots instead of creating parallel handoff files.

- **Project:** Treasury FX Engine (`TFX`) — Base Package `com.enterprise.tfx` (`project-profile.yaml`)
- **Last Updated:** `2026-12-22`
- **Active Branch:** `feat/audit-remediation` at `c07709b` (merged with `main` at `c07709b`; **not yet pushed** — `origin/main` is at `7e4a0eb`, `origin/feat/audit-remediation` is at `09e21a8`).
- **Uncommitted Working Tree:**
  - `M backend/src/main/java/com/enterprise/tfx/common/outbox/LoggingOutboxEventPublisher.java` — Replaced `@ConditionalOnMissingBean` with Spring 6.2 **`@Fallback`** to fix live startup crash (`OutboxRelayService` missing `OutboxEventPublisher`).
  - `?? backend/src/test/java/com/enterprise/tfx/common/outbox/OutboxRelayWiringTest.java` — `ApplicationContextRunner` regression test (default fallback + custom override independent of bean registration order).
  - `M frontend/target/antrun/build-main.xml` — Generated Maven antrun file (already matched by `.gitignore` from `cec7178`, still tracked in git index; do not commit unintended edits).

- **Current Stage (`[CURRENT]`):** Phases 1–4 + **Wave 2B (`V1..V13`, `98f090f`)** + **Wave 3A (`1336fb2`)** + **`@Fallback` Wiring Fix (`b6527c0`)** + **Header Pending Approvals Bell Badge (`uncommitted`)**:
  - **Auth Session TTL Hardening (`uncommitted`, 0 new deps, 0 new Flyway migrations):** Split infinite sliding refresh (`8h`) into configurable **Idle Timeout (`TFX_AUTH_REFRESH_TOKEN_TTL:2h`)** + **Absolute Session Lifetime (`TFX_AUTH_ABSOLUTE_SESSION_TTL:8h`)** capped per `family_id` via `UserSessionRepository.findFamilyOriginIssuedAtUtc(...)` (reuses `idx_user_sessions_family`), rejecting expired families with `SESSION_ABSOLUTE_EXPIRED` audit event; synced `tfx_session_hint` `Max-Age` to `2h`.
  - **Pending Approvals Bell (`GET /api/v1/fx-deals/pending-approvals`, 0 new deps, 0 new Flyway migrations):** Strict same-desk 4-eyes count & top-5 preview (`createdBy <> actorId` AND `updatedBy <> actorId`), gated on effective authority `FX_DEAL_APPROVE` (multi-role / custom-role ready), OpenAPI `tfx-v1.yaml` → `tfx-v1.d.ts`, Fluent 2 `<PendingApprovalsBell />` (`Popover` + `CounterBadge` cap `99+`, 4 async states, 30s visibility-aware polling + focus refetch + `tfx:fx-deals-updated` invalidation seam), and `/fx-deals?status=PENDING_APPROVAL` pre-filter (`RouterContext` query support).
  - **Live Neon DB Migration Confirmed (`logs/tfx-backend.log`, `2026-12-19T08:33Z`):** Flyway migrated `V11`, `V12`, and **`V13` cleanly (`now at version v13`)** and Hibernate `ddl-auto: validate` passed.
  - **Wave 3A Scheduled Workers (`1336fb2`, 0 new deps, 0 new Flyway migrations):**
    - `SchedulingConfig` (`tfx.scheduling.enabled`, `true` runtime / `false` in `backend/src/test/resources/application.yml`).
    - `IdempotencyPurgeJob` + `IdempotencyPurgeProperties` + `deleteExpiredRecordsBatch` (default `enabled=true`, independent short tx per batch, `maxBatchesPerRun`, MDC `traceId`, Micrometer `tfx.idempotency.purge.*` bounded tags).
    - `OutboxRelayJob` + `OutboxRelayService` + `OutboxRelayProperties` + `OutboxEventPublisher` / `LoggingOutboxEventPublisher` (`@Fallback`, uncommitted fix) + `OutboxEventMessage` + `claimPendingBatch` (`FOR UPDATE SKIP LOCKED`, `PUBLISH` or `ARCHIVE`→`ARCHIVED_MVP`, exponential backoff capped at `maxBackoff` → `FAILED`, `className`-only `last_error`, MDC `traceId` restore, Micrometer `tfx.outbox.relay.*` bounded tags). `tfx.outbox.relay.enabled` defaults to **`false`** per `ADR-0005`.
  - **Wave 2B (`98f090f`):** Pre-Trade Limit Engine & Management API/UI (`V10`, `V12`, `V13`, 4-layer `limit/` module, `LIMIT_READ`/`LIMIT_UPDATE`, Fluent 2 `/limits` UI, `AuthService.login()` lock refactor, `LimitSchemaPostgresIntegrationTest`, OpenAPI `tfx-v1.yaml` → `tfx-v1.d.ts`).
  - **Docs Sync:** `ADR-0005` (Wave 3A addendum), `architecture/INDEX.md`, `module-dependency-matrix.md`, `operations/INDEX.md`, `local-manual-test-guide.md` (`TC-23`), `rbac-security-governance.md`, `rbac-permission-catalog.md`.

- **Verification Status (Exact Commands Executed `2026-12-19`):**
  - **Pending Approvals Bell checks (`2026-12-20`):**
    - `.\mvnw.cmd -B -o -pl backend test "-Dtest=FxDealQueryServiceTest,FxDealControllerTest,RepositoryJpqlContractTest,ArchitectureBoundaryTest"` → `BUILD SUCCESS` (`Tests run: 16, Failures: 0, Errors: 0, Skipped: 0`).
    - `npm --prefix frontend run generate:openapi` Exit `0`, `typecheck` Exit `0`, `lint` Exit `0`, `build` Exit `0`, `PendingApprovalsBell.test.tsx` (`4/4`) & `FxDealsPanel.test.tsx` (`3/3`).
  - **After `@Fallback` fix:** `.\mvnw.cmd -B -o -pl backend test "-Dtest=OutboxRelayWiringTest,OutboxRelayServiceTest,OutboxRelayJobTest,ArchitectureBoundaryTest"` → `BUILD SUCCESS` (`Tests run: 19, Failures: 0, Errors: 0, Skipped: 0`).
  - **Wave 3A full backend suite (before `@Fallback` fix):** `.\mvnw.cmd -B -o -pl backend test` → `BUILD SUCCESS` (`Tests run: 151, Failures: 0, Errors: 0, Skipped: 1`; skipped = `LimitSchemaPostgresIntegrationTest`, Docker unavailable).
  - **Frontend full suite:** `npm --prefix frontend run test` → Exit `0` (`Test Files: 16 passed (16), Tests: 45 passed (45)` in 38.69s).
  - **Wave 2B checks (`98f090f`):** `generate:openapi` Exit `0`, `typecheck` Exit `0`, `lint` Exit `0` (0 warnings), `build` Exit `0`.

- **Not Executed / Open Risks (Honest Carry-Over):**
  - **Re-run `.\run-test.cmd` after `@Fallback` fix:** `logs/tfx-backend.log` is still from `15:33:10` (before fix). Run outside sandbox to confirm live startup, `TC-16..TC-23`, `OD-14` (`tfx_app`), and `/actuator/prometheus` (`tfx_idempotency_purge_*`).
  - **Full backend suite after `@Fallback` fix:** Only the 4 targeted test classes (`19/19`) were re-run after editing `LoggingOutboxEventPublisher.java`.
  - **PowerShell `exit=` blank quirk:** In `scripts/run-active-test.ps1:44`, `Start-Process -NoNewWindow -PassThru` may lose `ExitCode` unless `$null = $be.Handle` is cached right after start (left untouched to keep diff minimal).
  - **Git hygiene:** Consider `git rm --cached frontend/target/antrun/build-main.xml` in a follow-up commit so the ignored generated file stops showing as modified.
  - **Docker Testcontainers IT:** `LimitSchemaPostgresIntegrationTest` auto-skipped (Docker unavailable); native SQL `FOR UPDATE SKIP LOCKED` & `deleteExpiredRecordsBatch` not yet run against live PostgreSQL 16.
  - **Wave 3A Remote Broker Upgrade:** Before wiring a remote HTTP/Kafka `OutboxEventPublisher`, add Flyway `V14+` for two-phase lease (`lease_until_utc` / `PROCESSING`) so DB row locks are never held across remote I/O.
  - **CI Hardening (Requires Network):** `spotbugs-maven-plugin:4.8.6.0` not cached offline; `<failOnError>false</failOnError>`, `continue-on-error: true`, and unpinned `Dependency-Check_Action@main` remain open.
  - **Pre-Staging / Post-MVP:** KMS RSA keys (`RSK-02`), RBAC Model 2 Maker-Checker (`ADR-0007`), `OD-08` (NFR targets), `OD-09` (SSO/OIDC).

- **Next Recommended Stage (`[TARGET]`):**
  1. Re-run `.\run-test.cmd` locally to verify backend boots cleanly with `@Fallback` and run `TC-16..TC-23`.
  2. Commit & merge the `@Fallback` fix (`LoggingOutboxEventPublisher.java` + `OutboxRelayWiringTest.java` + `SESSION_HANDOFF.md`) and push `main` / `feat/audit-remediation` (optional: untrack `frontend/target/antrun/build-main.xml`).
  3. **Wave 3B:** `/plan` Contract-First BRD/ADR/OpenAPI design for Settlement / SSI / ISO 20022 (and `V14` two-phase outbox lease if introducing a remote broker).
