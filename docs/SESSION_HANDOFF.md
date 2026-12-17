# Active Session Handoff (`docs/SESSION_HANDOFF.md`)

> **Single Session State SSOT** — Keep ≤ 100 lines. Archive obsolete snapshots instead of creating parallel handoff files.

- **Project:** Treasury FX Engine (`TFX`) — Base Package `com.enterprise.tfx` (`project-profile.yaml`)
- **Last Updated:** `2026-12-18`
- **Current Stage (`[CURRENT]`):** **Phase 1** (Auth Option A + Admin User Management `V2` + Append-Only Audit + Dynamic RBAC `V3`), **Phase 2** (`V4` Idempotency/Outbox, `ADR-0008` `desks` ownership `Accepted`, `V5` Reference Data + Book STP Config + `BusinessDayCalculator`), **Phase 3** (`V6` FX Spot Deals + Frontend Fluent 2 FX & Reference Data screens), and **V7 Reference Data Configuration + RBAC Grants** (`POST`/`PATCH` for currencies, currency pairs, counterparties, holidays; `REF_DATA_CREATE`/`REF_DATA_UPDATE` granted to `SYSTEM_ADMIN` & `BO_OPERATOR`; 17 synthetic test users) completed on branch `feat/idempotency-outbox-fxSpot`.
- **Next Stages (`[TARGET]`):** Pre-Staging Hardening (`OD-14`, `OD-15`, `ADR-0007` Model 2 Maker-Checker) -> Wave 2B (`V7` Pre-Trade Counterparty Limit Engine) -> Wave 3 (Outbox Relay + Settlement/ISO 20022).

---

## 1. Approved Architecture & Contract SSOT
- **ADRs (`docs/architecture/adr/`):** `ADR-0001..0007` (`Approved`) + `ADR-0008` (`Accepted` `2026-12-17` — `auth/` retains `desks` ownership; `common.security.DeskLookupPort` + `DeskScopeGuard` expose read/scope boundaries). Do NOT alter without Human Approval Gate (`AGENTS.md` §5).
- **Open Decisions (`docs/architecture/open-decisions.md`):** `OD-01..06`, `OD-10..13` **Closed**; `OD-07` defaulted; `OD-08`/`OD-09` post-MVP; `OD-14` open & `OD-15` partial (SCA/SAST open) pre-staging.
- **OpenAPI 3.1 Contract:** `docs/architecture/openapi/tfx-v1.yaml` (includes additive Option A GET `/currencies`, `/holidays`, `/spot-date`) -> generates `frontend/src/api/generated/tfx-v1.d.ts` (never hand-edit).
- **RBAC Governance (`ADR-0007`):** `docs/security/rbac-permission-catalog.md` + `docs/security/rbac-security-governance.md` (Option T1 clean cutover, `SYSTEM_ADMIN`/`AUDITOR` locked, Model 1 MVP -> Model 2 Maker-Checker before Staging/Prod).

## 2. Implemented Modules Snapshot (`[CURRENT]`)
- **Backend (`backend/`, Java 17 / Spring Boot 3.4.5 / PostgreSQL + Flyway `V1..V7`):**
  - `common/` — RFC 7807 `GlobalExceptionHandler`, `SecurityConfig` (deny-by-default), `JwtAuthenticationFilter`, `DeskLookupPort`, `DeskScopeGuard`, `TraceCorrelationFilter`, `MaskingUtils`, UTC `ClockConfig`, `common.idempotency` (`IdempotencyService`, `RequestPayloadHasher`, `V4`), `common.outbox` (`OutboxEventWriter`, `V4`).
  - `auth/` — Strict acyclic 4-layer DAG (`ArchitectureBoundaryTest` + `RepositoryJpqlContractTest`); RS256 RAM JWT + rotating `HttpOnly` cookie + lockout + reuse detection + User Management (`V2`) + Dynamic RBAC (`V3`, `V7` custom roles `REF_DATA_EDITOR`/`FX_VIEWER`/`BO_VIEWER`) + `JpaDeskLookupAdapter` (`ADR-0008`).
  - `referencedata/` — Strict acyclic 4-layer DAG (`V5`, `V7`): `currencies`, `currency_pairs`, `books` (Book STP Config), `counterparties`, `holiday_calendars` (soft-deactivate `status` + `version`), `BusinessDayCalculator` (`T+2`, `T+1` USD/CAD, `T+0`, roll conventions), `ReferenceDataQueryService`, `ReferenceDataCommandService` (`REF_DATA_CREATE`/`REF_DATA_UPDATE` audited + outbox), `BookStpConfigService` (`BOOK_STP_UPDATE`).
  - `fxdeal/` — Strict acyclic 4-layer DAG (`V6`): `fx_deals` (DB SoD/STP `CHECK` constraints), `fx_deal_legs`, `contractual_cashflows`, `trade_events`, `FxCalculator`, `FxDealStateMachine`, `StpPolicyEvaluator` (VND cross-pair fail-safe to 4-eyes), `FxDealCommandService` (Idempotency + Outbox + `PreTradeLimitPort` `SKIPPED_MVP` + Desk Anti-IDOR), `FxDealQueryService`.
  - `audit/` — Flat append-only module (`trg_audit_events_immutable` DB trigger + `GET /api/v1/audit-events`).
  - `limit/` — Flat `PreTradeLimitPort` + `NoOpPreTradeLimitAdapter` (`SKIPPED_MVP`; Wave 2B hook).
- **Frontend (`frontend/`, React 18 / TS 5 / Fluent 2 `@fluentui/react-components` + Tailwind CSS v4 / Vite 6 / Vitest):**
  - `App.tsx`, `index.css`, `api/client.ts`, `components/ui/` (`flatTableStyles.ts` `useFlatTableStyles` applied on every Fluent `<Table>`), `features/{auth,users,roles,audit,referencedata,fxdeals}/`, `lib/`, `routes/` (`/fx-deals`, `/reference-data`, `/users`, `/roles`, `/`), `ui-playground/` (DEV-only at `/ui-playground`).
- **Build, CI/CD & Local Ops:** Unified sequential Maven workspace (`pom.xml`, `-Xmx2g` in `.mvn/jvm.config`), `.github/workflows/{ci,backend-ci-cd,frontend-ci-cd}.yml`, `run-test.cmd` / `run-test-skiptest.cmd` / `stop-test.cmd`.

## 3. Environment & Synthetic DEV Notes (`.env` — Gitignored)
- Template: `.env.example`. Critical keys: `TFX_DB_URL` (Neon `-pooler`), `TFX_FLYWAY_URL` (direct Neon endpoint without `-pooler` per `OD-10`), `TFX_DEV_SEED_ENABLED`, `TFX_DEV_SEED_PASSWORD`, `TFX_AUTH_COOKIE_SECURE`, `TFX_JWT_PRIVATE_KEY_PEM` / `TFX_JWT_PUBLIC_KEY_PEM`.
- **Seeded Synthetic Accounts (17 accounts, BCrypt 12):** `trader_hcm01/02`, `supervisor_hcm01`, `fx_viewer_hcm01` (`FX_HCM`); `trader_hn01`, `supervisor_hn01`, `fx_viewer_hn01` (`FX_HN`); `risk_mo01/02` (`MO_RISK` ± `REF_DATA_EDITOR`); `bo_ops01/02` (`BO_OPERATOR` / `BO_VIEWER`); `fin_viewer01/02` (`FINANCE_VIEWER` ± `REF_DATA_EDITOR`); `auditor01/02` (`AUDITOR`); `admin01/02` (`SYSTEM_ADMIN`).

## 4. Critical Technical Conventions & Known Risks
- **Hibernate 6 Assigned-UUID Entities:** Leave `@Version Long version = null` on new inserts, or implement `Persistable<UUID>` when there is no `@Version`. Use `@JdbcTypeCode(SqlTypes.CHAR)` on `CHAR(n)` columns (`request_sha256`, `refresh_token_hash`).
- **PostgreSQL 18.7 vs Flyway 10.20:** Neon runs PG 18.7 while Flyway 10.20 officially targets up to PG 17 — watch migration output closely when applying `V4..V7` live on Neon.
- **Pre-Staging Security Actions:** Rotate `TFX_DB_PASSWORD`; configure KMS/Vault RS256 keys; enable RBAC Model 2 Maker-Checker; remove hardcoded Neon fallback (`OD-14`); add SCA/SAST to CI (`OD-15`); replace `NoOpPreTradeLimitAdapter` in Wave 2B.
- **Local Constraints (`.agents/local-env.md`):** Never run Backend & Frontend full test suites concurrently; ask before starting Docker/Testcontainers.
