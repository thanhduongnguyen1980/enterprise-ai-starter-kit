# Active Session Handoff (`docs/SESSION_HANDOFF.md`)

> **Single Session State SSOT** — Keep ≤ 100 lines. Archive obsolete snapshots instead of creating parallel handoff files.

- **Project:** Treasury FX Engine (`TFX`) — Base Package `com.enterprise.tfx` (`project-profile.yaml`)
- **Last Updated:** `2026-12-19`
- **Active Branch:** `fix/audit-p0-remediation` (branched from `main` @ `bc12f6f`; working tree has **Batch 1+2+3 committed** + **Wave 2B complete**).
- **Current Stage (`[CURRENT]`):** Phases 1–4 Complete (`V1..V9`, Auth Option A, Dynamic RBAC, Idempotency/Outbox, `ADR-0008`, Reference Data, FX Spot Deals, Fluent 2 UI) + **Batch 1 Critical Audit Remediation** (`V9` least-privilege reconciliation, JWT fail-fast, `@PreAuthorize` scanner fix, `RoleEntity` & `OutboxEventPayload` fixes, Dockerfile/scripts hardening) + **Phase 4 CI/CD Hardening** (OWASP Dependency Check SCA, CodeQL SAST Java/TypeScript, SpotBugs static analysis, `backend-ci-cd.yml` typo fix, PR triggers) + **Batch 2** (FEAT-005..014 implemented & tested) + **Batch 3 Documentation Sync** (README.md, module-dependency-matrix.md, open-decisions.md, local-manual-test-guide.md, testing.md slate-* fix) + **Wave 2B Pre-Trade Counterparty Limit Engine** (`V10__init_limits.sql`, `DatabasePreTradeLimitAdapter`, `tfx.features.limit-check.enabled=true`, `SELECT ... FOR UPDATE` pessimistic locking, fail-closed, VND base currency, RESERVED/CONSUMED/RELEASED lifecycle, breach audit trail).
- **Next Stages (`[TARGET]`):** Commit Wave 2B -> **Wave 3** (Outbox Relay + Settlement/ISO 20022).

---

## 1. Approved Architecture & Contract SSOT
- **ADRs (`docs/architecture/adr/`):** `ADR-0001..0007` (`Approved`) + `ADR-0008` (`Accepted` `2026-12-17` — `auth/` retains `desks` ownership; `common.security.DeskLookupPort` + `DeskScopeGuard` expose read/scope boundaries). Do NOT alter without Human Approval Gate (`AGENTS.md` §5).
- **Open Decisions (`docs/architecture/open-decisions.md`):** `OD-01..06`, `OD-10..15` **Closed**; `OD-07` defaulted; `OD-08`/`OD-09` post-MVP; `OD-14` (`tfx_app` runtime separation, `V9` + `TFX_FLYWAY_USERNAME` added, live Neon verification pending) **Open** pre-staging.
- **OpenAPI 3.1 Contract:** `docs/architecture/openapi/tfx-v1.yaml` (36 endpoints, 39 `errorCode`s) -> `frontend/src/api/generated/tfx-v1.d.ts` (never hand-edit).
- **RBAC Governance (`ADR-0007`):** `docs/security/rbac-permission-catalog.md` + `docs/security/rbac-security-governance.md` (`SYSTEM_ADMIN`/`AUDITOR` locked; Model 1 MVP -> Model 2 Maker-Checker required before Staging/Prod).

## 2. Batch 1 Remediation Applied (Uncommitted on `fix/audit-p0-remediation`)
- **Secrets, Deps & Hygiene:** Removed hardcoded `SYSTEM_ADMIN` seed password & enabled flag from `application-local.yml`; removed `PROJECT_AUDIT_REVIEW.md` and `OpenApiContractTest.java.bak`; removed unapproved `springdoc-openapi-starter-webmvc-ui` from `backend/pom.xml`; cleaned `backend/src/test/resources/application.yml` (removed `.env` import, driverless H2, hardcoded password); sanitized `.env.example` and `.gitignore`.
- **DB & Flyway (`OD-14`):** Decoupled `TFX_FLYWAY_USERNAME`/`TFX_FLYWAY_PASSWORD` in `application.yml`; added `V9__reconcile_tfx_app_least_privilege_grants.sql` (grants across all 19 `V1..V7` tables + `fx_deal_ref_seq`, revokes write on `permissions`/`desks` & `DELETE` on `users`/`user_sessions`, adds `BEFORE TRUNCATE` on `audit_events` and append-only triggers on `trade_events`).
- **Backend Critical Fixes:** `RoleEntity.version = null` (fixes Hibernate 6.6 `merge()` 409 on role create); `OutboxEventPayload` allows `null` map values; `JwtTokenService` + `AuthProperties` fail-fast when `allow-ephemeral-keys=false` + startup RSA keypair self-check + `kid` check; `DevUserSeeder` guarded by `@Profile({"local","dev","test"})`; `PermissionCatalogIntegrityValidator` fixed (`classpath*:`, `CachingMetadataReaderFactory`, SpEL regex, fail-closed on empty set, constructor DI, `current_user` privilege check).
- **Docker & Scripts:** `backend/Dockerfile` creates/chowns `/app/logs`; `scripts/generate-jwt-keys.ps1` outputs PKCS#8/X.509 (`ExportPkcs8PrivateKey` / `openssl` fallback); `run-test.cmd` drops `-NonInteractive` & `pause`; `scripts/run-active-test.ps1` resolves `JAVA_HOME`/`PATH` and fails on readiness timeout.
- **Verification (Post-Batch 1):** Backend `.\mvnw.cmd -B -o -pl backend test` **121/121 passed** (`ArchitectureBoundaryTest` 10/10, `RepositoryJpqlContractTest` 2/2, plus new tests in `JwtTokenServiceTest`, `PermissionCatalogIntegrityValidatorTest`, `OutboxEventPayloadTest`). Frontend `typecheck` + `lint` + `vitest` **14/14 files (40/40 tests) passed**.

## 3. Phase 4 CI/CD Hardening Applied (Committed on `fix/audit-p0-remediation`)
- **`ci.yml`:** Added OWASP Dependency Check (Java SCA), CodeQL SAST (Java + JS/TS), SpotBugs static analysis, Maven cache, `security-events: write` permissions.
- **`backend-ci-cd.yml`:** Fixed typo line 8 (`Backend-cd-cd.yml` -> `backend-ci-cd.yml`); added PR triggers; added OWASP Dependency Check, CodeQL SAST, SpotBugs.
- **`frontend-ci-cd.yml`:** Added npm audit SCA, CodeQL SAST (JS/TS), `security-events: write` permissions.
- **Suppression files:** `backend/suppression.xml`, `spotbugs-include.xml`, `spotbugs-exclude.xml`.
- **Verification:** All backend/frontend tests pass; OpenAPI drift check passes.

## 4. Carry-Over Backlog for Next Session (`Batch 2` & `Batch 3`)
- **Batch 2 (High/Medium Code & Tests):**
  - *Backend:* Fix 4-eyes Maker-Swap (`updatedBy`) & active RefData re-validation in `FxDealCommandService.approveDeal`; fix 15m brute-force lockout `users.status='LOCKED'` refresh loop (`AuthService`, `UserSessionRepository`, `UserRepository`); add `AUDITOR_REQUIRED_FLOOR`, `PESSIMISTIC_READ` on role resolution, `.filter(RoleEntity::isActive)` in `UserEntity.resolveRoleCodes()`; replace JPQL `(:param IS NULL)` in `HolidayCalendarRepository`/`CounterpartyRepository` & cap `NUMERIC(19,4)` digits in `FxCalculator`/DTOs; handle 404/405/415 in `GlobalExceptionHandler`; mask `Collection<String>` in `MaskingUtils`; use `RoundingMode.CEILING` in `StpPolicyEvaluator`.
  - *Frontend:* Fix `logoutAll` false-success notice & remove `skipAuthRefresh: true` on `logoutAllApi`/`changePasswordApi`; add auth-epoch guard & stale-token check in `AuthProvider`/`client.ts`; replace coarse `canAdmin` & gate `Sessions`/`Audit History` tabs; persist per-action `Idempotency-Key` in `FxDealDetailDrawer`; fix 6x reload loop in `useReferenceData`; move `src/hooks/useNavigationPermissions.ts` into `src/routes/` & complete `AppRoutes.tsx`; restore `"Treasury FX Engine"` in `LoginForm.tsx` & update stale banner in `SessionPanel.tsx`.
- **Batch 3 (Doc Sync Only):** Sync `README.md`, `module-dependency-matrix.md`, `open-decisions.md` (`RSK-01`/`RSK-02`), `local-manual-test-guide.md`, `.agents/skills/frontend-patterns/references/testing.md` (`slate-*` contradiction), and (with human approval) ADR/RBAC/OpenAPI `[CURRENT]` labels.
- **Note:** `feat/idempotency-outbox-fxSpot` has 1 doc commit (`7a8611c`: N+1 rule) ahead of `main`; cherry-pick or merge as needed when landing. Also rotate `TFX_DEV_SEED_PASSWORD` on any shared env where the old `application-local.yml` password was seeded.
