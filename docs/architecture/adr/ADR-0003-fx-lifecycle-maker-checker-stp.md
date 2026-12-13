# ADR-0003: FX Spot Lifecycle Separation, Default 4-Eyes Maker-Checker & Configurable STP

- **Status:** `Approved`
- **Date:** `2026-12-14`
- **Owner:** `Software Architect / Business Owner`
- **State Label:** `[TARGET]`

## 1. Context & Problem Statement
Treasury systems suffer severe operational failures when Trade, Settlement, and Accounting states are conflated or when Segregation of Duties (SoD) is bypassed. MVP starts with **FX Spot** (leaving room for Money Market, FX Forward/Swap later), requires **4-eyes Maker-Checker on every deal by default**, and must support **configurable Straight-Through Processing (STP)** only when explicitly enabled on a Book.

## 2. Decision Drivers (NFRs & Constraints)
- **Security / Compliance:** `maker_checker_required: true`; enforce `approved_by != created_by` in both application service and PostgreSQL constraints; Desk-level Anti-IDOR.
- **Data Integrity:** Separate Trade Lifecycle (`fx_deals.status`) from future Settlement and Accounting statuses; persist 2 `fx_deal_legs` and 2 `contractual_cashflows` using `BigDecimal` / `NUMERIC`.
- **Auditability:** Distinguish `MAKER_CHECKER` approvals from `STP_AUTO` bookings transparently in DB, API, and `audit_events`.

## 3. Options Considered
### Option 1: Strict 4-Eyes Default + Book-Level Configurable STP (`approval_mode` + Dual DB Constraint)
- **Pros:** Safe by default (`books.stp_enabled = FALSE`); supports controlled STP under `stp_max_amount_vnd` with full audit; DB constraint guarantees a Maker can never self-approve (`approved_by IS NULL` for `STP_AUTO`, `approved_by <> created_by` for `MAKER_CHECKER`).
- **Cons / Risks:** Adds `stp_enabled` / `stp_max_amount_vnd` administration endpoint which must itself be tightly restricted and audited.

### Option 2: Hard-Coded Mandatory 4-Eyes Only (No STP Option)
- **Pros:** Simpler submit transition.
- **Cons / Risks:** Does not meet confirmed stakeholder requirement for optional configured STP.

## 4. Decision
Adopt **Option 1**:
- MVP scope is **FX Spot** (`fx_deals`, `fx_deal_legs`, `contractual_cashflows`, `trade_events`).
- `fx_deals.status` tracks Trade Lifecycle only (`DRAFT`, `PENDING_APPROVAL`, `BOOKED`, `REJECTED`, `CANCELLED`, `MATURED`); API exposes independent `settlementStatus` (`NOT_INITIATED`) and `accountingStatus` (`NOT_GENERATED`) projections.
- Every deal requires 4-eyes approval by default; `STP_AUTO` triggers only when `books.stp_enabled = TRUE` and the deal value is within `stp_max_amount_vnd`.
- Anti-IDOR restricts `FO_TRADER` and `FO_SUPERVISOR` strictly to deals within their assigned `DESK`.

## 5. Consequences & Migration Plan
- **Trade-offs:** Any change to Book STP configuration is restricted to `BOOK_STP_ADMIN` and writes before/after `audit_events`.
- **Follow-up tasks:** Update `project-profile.yaml`, specify `/api/v1/fx-deals` and `/api/v1/reference-data/books/{bookId}/stp-config` in `tfx-v1.yaml`, implement in Phases 2–3.
