# Business Requirement Specification: Treasury FX Spot MVP (`TFX`)

- **Status:** `Approved` *(MVP Scope Confirmed)*
- **Owner (BA):** `Business Analyst / Treasury Product Owner`
- **Last Updated:** `2026-12-14`

## 1. Business Goal & Scope
- **In Scope (MVP Wave 1–2A):**
  - Built-in Authentication & Session management (Option A: RS256 Access JWT in RAM + Rotating `HttpOnly` Refresh Cookie + DB Sessions with Reuse Detection & Lockout).
  - Reference Data (`currencies`, `currency_pairs`, `books` with Book-level STP config, `counterparties`, `holiday_calendars`).
  - FX Spot Deal lifecycle: Capture (`DRAFT`), Edit (`DRAFT`), Submit (`PENDING_APPROVAL` default 4-eyes OR `BOOKED` via configured STP), Approve (`BOOKED`), Reject (`REJECTED`), Cancel (`CANCELLED`), Blotter search, 2 Contractual Cashflows generation, and Audit Trail query.
  - Architecture-ready `PreTradeLimitPort` hook returning explicit `SKIPPED_MVP` (never falsely returning `PASSED`).
- **Out of Scope (Deferred to Later Waves):**
  - **Wave 2B:** Counterparty Limit calculation/locking engine (`V10__init_limits.sql`, `DatabasePreTradeLimitAdapter`, `LimitBreachEventWriter`, `tfx.features.limit-check.enabled=true`).
  - Settlement, SSI, Payment Hub & SWIFT ISO 20022 (**Wave 3**).
  - Accounting Subledger, GL Posting & EOD (**Wave 4**).
  - Market Risk (VaR/ES, Valuation, IPV) (**Wave 5**), Money Market / FX Forward / Swap / Securities / Derivatives (**Wave 6**), AWS Hybrid Cloud & Enterprise SSO/MFA (**Wave 7**).

## 2. Business Rules & Calculations
| Rule ID | Rule Description | Edge Cases / Precision |
|---|---|---|
| `BR-AUTH-01..03` | Password ≥ 12 chars (Argon2id/BCrypt), lockout 15m after 5 failures, 15m Access JWT (RAM), 8h Rotating Refresh Cookie (`HttpOnly`), family revocation on reuse. | UTC via `java.time.Clock`; zero token/password logging. |
| `BR-FX-01..02` | Active ISO 4217 currency pair (`base != quote`); `quoteAmount = baseAmount * dealRate`. | `BigDecimal` only (never `MathContext` in `multiply`); `RoundingMode.HALF_UP`; scale from currency/pair metadata; `baseAmount > 0`, `dealRate > 0`; API DTOs use `BigDecimal` + `@JsonFormat(shape = JsonFormat.Shape.STRING)` + `write-bigdecimal-as-plain: true`. |
| `BR-FX-03..04` | `trade_date` in `Asia/Ho_Chi_Minh`; `value_date >= trade_date` (default `T+2`), must be a business day for both currencies; rate within `max_tolerance_bps` (default `±200 bps`). | Reject weekends/holidays and out-of-tolerance rates with `422 BUSINESS_RULE_VIOLATION`. |
| `BR-FX-05` | Every `BOOKED` FX Spot deal generates exactly 2 opposing `contractual_cashflows` (`RECEIVE` / `PAY`) on `value_date`. | Immutable after booking; marked `CANCELLED` only upon controlled deal cancellation. |
| `BR-SOD-01` | 4-eyes Maker-Checker mandatory by default (`approved_by != created_by`, `FO_SUPERVISOR` in same `DESK`). | Enforced at both Application Service and PostgreSQL `CHECK` constraint. |
| `BR-STP-01` | Auto-booking (`DRAFT -> BOOKED`, `approval_mode = STP_AUTO`, `approved_by = NULL`) allowed ONLY when `books.stp_enabled = TRUE` and `CEILING`-rounded VND exposure `<=` exact `stp_max_amount_vnd` (never round threshold UP). | Default `stp_enabled = FALSE`; full audit trail (`DEAL_AUTO_BOOKED_STP`). |
| `BR-IDOR-01` | `FO_TRADER` and `FO_SUPERVISOR` access strictly scoped to their assigned `DESK` (`desk_id IN user.deskIds`). | Cross-desk access returns `403`/`404` + `DENIED` audit event. |
| `BR-LIM-01` | `fxdeal` invokes `PreTradeLimitPort` on submit/approve/reject/cancel; MVP adapter returns `SKIPPED_MVP` transparently. | Wave 2B replaces with Fail-Closed `SELECT ... FOR UPDATE` engine. |

## 3. State Transitions & Authorization
- **Trade Lifecycle (`fx_deals.status`):** `DRAFT -> PENDING_APPROVAL -> BOOKED | REJECTED | CANCELLED`; optional configured STP: `DRAFT -> BOOKED (STP_AUTO)`; `BOOKED -> CANCELLED` (by `FO_SUPERVISOR` in same Desk with mandatory reason) or `MATURED` (Wave 3/EOD).
- **Independent Projections:** `settlementStatus = NOT_INITIATED` (Wave 3), `accountingStatus = NOT_GENERATED` (Wave 4).
- **Roles:** `FO_TRADER`, `FO_SUPERVISOR`, `MO_RISK`, `BO_OPERATOR` (holds `REF_DATA_CREATE`/`REF_DATA_UPDATE` per `V7`), `FINANCE_VIEWER`, `AUDITOR` (read-only audit & trades), `SYSTEM_ADMIN` (users/roles/sessions/STP config, no trading rights). Custom roles added in `V7`: `REF_DATA_EDITOR`, `FX_VIEWER`, `BO_VIEWER`.

## 4. Acceptance Criteria (Given / When / Then)
- **AC-01 (Happy Path — 4-Eyes):** Given `stp_enabled=false`, when `FO_TRADER` creates & submits `BUY 1,000,000.00 USD @ 25000.000000`, deal enters `PENDING_APPROVAL` (`quoteAmount="25000000000"`, `limitCheckStatus="SKIPPED_MVP"`); when `FO_SUPERVISOR` (same Desk, different user) approves, deal becomes `BOOKED` with 2 `contractual_cashflows`, `FxDealBooked` outbox event, and `audit_events`.
- **AC-02 (Configured STP):** Given `stp_enabled=true` and `stp_max_amount_vnd=5000000000`, deals ≤ 5B VND auto-book (`STP_AUTO`, `approvedBy=null`); deals > 5B VND route to `PENDING_APPROVAL`.
- **AC-03 (Validation / Idempotency):** Invalid amounts/holidays return `400`/`422` RFC 7807 with `traceId`; duplicate `Idempotency-Key` with same body replays stored response; different body returns `409 IDEMPOTENCY_CONFLICT`.
- **AC-04 (Security / SoD / Anti-IDOR):** Maker self-approval returns `403 MAKER_CHECKER_VIOLATION`; cross-desk read/mutate returns `403`/`404` + `DENIED` audit event; refresh token reuse revokes entire session family.

## 5. Open Questions
| ID | Question | Owner | Status |
|---|---|---|---|
| OD-07 | Confirm MVP FX defaults (`USD/VND`, `EUR/VND`, `EUR/USD`, `JPY/VND`, `HALF_UP`, `T+2`, `±200 bps`) with Finance before Phase 3 UAT | Treasury / Finance | Defaulted |
| OD-08 | Establish formal BIA NFR targets (TPS, P95, RTO/RPO, audit retention) before Production | Ops / Compliance | Open (Post-MVP) |
