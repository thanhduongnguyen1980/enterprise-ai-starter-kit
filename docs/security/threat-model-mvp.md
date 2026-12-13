# Threat Model (STRIDE): Treasury FX Engine (`TFX`) MVP

- **Scope & Trust Boundaries:** `Managed Browser (React SPA) -> TLS 1.2+ -> Spring Boot 3.x API (Modular Monolith) -> PostgreSQL 16`
- **Compliance Frameworks:** `ISO/IEC 27001`, `NHNN Information Security & FX Controls` (`PCI-DSS` excluded)
- **Data Classification Handled:** `Internal`, `Confidential` (user email/name, counterparty/deal details), `Restricted` (passwords, password hashes, JWTs, refresh tokens, signing keys)

| STRIDE | Threat Scenario | Likelihood / Impact | Concrete Mitigation | Verification |
|---|---|---|---|---|
| **Spoofing** | Stolen Access JWT via XSS or replayed Refresh Token | Med / High | Access JWT kept strictly in React memory (zero `localStorage`); Refresh Token in `HttpOnly; Secure; SameSite=Strict` cookie; RS256 signature validation; Refresh Rotation + Reuse Detection revoking entire `family_id`; brute-force lockout | AuthN negative tests, cookie flag & reuse detection tests |
| **Tampering** | Client injects `status=BOOKED`, `approvalMode=STP_AUTO`, or forged `quoteAmount` | Med / High | Strict Java `record` DTOs exclude derived/state fields; server-side `BigDecimal` calculation; `@Valid` + `FxDealStateMachine` + `StpPolicyEvaluator` reading DB Book config | `@WebMvcTest` validation & state-transition negative tests |
| **Repudiation** | Disputed trade booking, approval, or STP configuration change | Med / High | Append-only `audit_events` (`tfx_app` DB role granted `INSERT`/`SELECT` only) + immutable `trade_events` with `actor_id`, UTC timestamp, and `trace_id` | Audit persistence & DB privilege tests |
| **Info Disclosure** | Cross-Desk IDOR (`GET /api/v1/fx-deals/{otherDeskDeal}`) or secrets/stack traces leaked in logs/errors | High / High | `DeskScopeGuard` filters all FO queries/mutations by `desk_id IN user.deskIds()`; centralized RFC 7807 `GlobalExceptionHandler` strips stack traces/SQL; `MaskingUtils` redacts logs | Cross-Desk IDOR test & log masking inspection |
| **Denial of Service** | Unbounded Blotter query (`size=100000`) or login brute-force flood | Med / Med | Hard pagination cap (`default=20, max=100`); login attempt lockout & rate limit; HikariCP pool bounds & query timeouts | Pagination boundary & lockout tests |
| **Elevation of Privilege** | `FO_TRADER` self-approves deal or enables `stp_enabled` on a Book | Low / High | Deny-by-default `SecurityFilterChain`; distinct authorities (`FX_DEAL_CREATE`, `FX_DEAL_APPROVE`, `BOOK_STP_ADMIN`); Maker-Checker enforced in service AND PostgreSQL `CHECK` constraint | Role matrix & Maker-Checker negative tests |
