# ADR-0004: Architecture-Ready Pre-Trade Limit Port (Deferred Engine to Wave 2B)

- **Status:** `Approved`
- **Date:** `2026-12-14`
- **Owner:** `Software Architect`
- **State Label:** `[TARGET]`

## 1. Context & Problem Statement
Full Counterparty Limit management (limit hierarchy, currency conversion, pessimistic locking `SELECT ... FOR UPDATE`, fail-closed timeouts, and MO override workflow) adds significant scope to initial MVP delivery. Stakeholders decided to **establish the architectural boundary now** and **defer the actual Limit Engine implementation to Wave 2B**.

## 2. Decision Drivers (NFRs & Constraints)
- **Honest Controls:** System must NEVER report a skipped control as `PASSED` (per Treasury governance standards).
- **Minimal Blast Radius (Ponytail Enterprise):** Avoid creating unused limit tables or dead endpoints in MVP while preventing future rewrites of `fxdeal/`.

## 3. Options Considered
### Option 1: Port/Adapter Boundary (`PreTradeLimitPort`) + `NoOpPreTradeLimitAdapter` (`SKIPPED_MVP`)
- **Pros:** `fxdeal/` invokes `PreTradeLimitPort` on every submit/approve/reject/cancel from day one; MVP records `limit_check_status = SKIPPED_MVP` transparently on `fx_deals` and in `audit_events`; zero dead DB tables; Wave 2B plugs in `V5__init_limits.sql` + `DatabasePreTradeLimitAdapter` via config flag.
- **Cons / Risks:** Operators must understand that counterparty exposure is not enforced until Wave 2B is enabled.

### Option 2: Build Full Counterparty Limit Engine in MVP
- **Pros:** Immediate pre-trade exposure enforcement.
- **Cons / Risks:** Delays core Auth + FX Spot delivery and contradicts approved MVP scope.

## 4. Decision
Adopt **Option 1**. Define `com.enterprise.tfx.limit.application.PreTradeLimitPort` and `NoOpPreTradeLimitAdapter` (enabled when `tfx.features.limit-check.enabled=false`), returning explicit `SKIPPED_MVP` status persisted on `fx_deals.limit_check_status`.

## 5. Consequences & Migration Plan
- **Trade-offs:** Explicit `// shortcut:` marker on `NoOpPreTradeLimitAdapter` pointing to Wave 2B replacement (`V5__init_limits.sql`, `SELECT ... FOR UPDATE`, Fail-Closed `503`/`422`).
- **Follow-up tasks:** Wire `PreTradeLimitPort` in Phase 2/3; schedule Wave 2B immediately after MVP UAT.
