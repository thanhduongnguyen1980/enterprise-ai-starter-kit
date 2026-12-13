# Open Architectural & Business Decisions

> Single tracker for unresolved decisions. Clear items here by converting them into Approved ADRs or BRD updates.

| ID | Topic | Blocking Scope | Owner | Status | Resolution / Link |
|---|---|---|---|---|---|
| OD-01 | MVP Product Scope (FX Spot vs Multi-Product) | Phase 0 / Trade Core | Business Owner | **Closed** | FX Spot first; extensible `fx_deal_legs` schema (`ADR-0003`) |
| OD-02 | Maker-Checker & STP Policy | Phase 0 / FX Workflow | Business Owner / Compliance | **Closed** | 4-eyes mandatory by default (`maker_checker_required: true`) + configurable Book-level STP (`ADR-0003`) |
| OD-03 | Compliance Framework (`PCI-DSS` vs Banking/NHNN) | Security Baseline | Security / Compliance | **Closed** | Removed `PCI-DSS`; retained ISO/IEC 27001 + NHNN controls (`project-profile.yaml`) |
| OD-04 | MVP Authentication & Session Strategy | Phase 1 (`auth/`) | Tech Lead / Security | **Closed** | Option A: Built-in RS256 RAM JWT + Rotating HttpOnly Refresh Cookie behind `CurrentUserProvider` (`ADR-0002`) |
| OD-05 | Pre-Trade Counterparty Limit Engine | Phase 2–3 / Wave 2B | Architect / Risk | **Closed** | Architecture-ready `PreTradeLimitPort` (`SKIPPED_MVP`) implemented in Phase 0; full Limit Engine deferred to Wave 2B (`ADR-0004`) |
| OD-06 | Anti-IDOR Data Isolation Scope | Phase 1–3 (`fxdeal/`) | Security / BO | **Closed** | Scoped to same `DESK` (`DeskScopeGuard` implemented in Phase 0) (`ADR-0003`) |
| OD-07 | FX Spot Calculation & Cancellation Conventions | Phase 3 (`fxdeal/`) | Treasury / Finance | **Defaulted** | MVP defaults: `USD/VND`, `EUR/VND`, `EUR/USD`, `JPY/VND`; `HALF_UP`; `T+2`; `±200 bps`; `FO_SUPERVISOR` cancel with reason (`docs/domain/fx-spot-brd.md`) |
| OD-08 | Formal NFR Quantitative Targets (TPS, P95, RTO/RPO, Retention) | Pre-Production BIA | Ops / Compliance | **Open (Post-MVP)** | MVP defaults: Idempotency TTL 24h, benchmark target P95 <300ms read / <500ms write; confirm via formal BIA before Production |
| OD-09 | Enterprise SSO/OIDC & MFA Provider | Wave 7 / Production | Security / IT | **Open (Post-MVP)** | Swap `auth/` issuer behind `CurrentUserProvider` when corporate IdP (Keycloak/Azure AD) is provisioned |
| OD-10 | Neon Pooler vs Direct Endpoint for Flyway Migrations | Phase 1 (`V1` Migration) | Dev / Ops | **Closed** | Configured `spring.flyway.url` (`TFX_FLYWAY_URL` direct Neon endpoint without `-pooler`) alongside `TFX_DB_URL` (`-pooler` for HikariCP) and env-gated `baseline-on-migrate`; verified live against Neon PostgreSQL (`flyway_schema_history` v1 + Hibernate `ddl-auto: validate`) |
| OD-11 | Frontend Styling Framework (Tailwind CSS) & Phase 1 JWT Library | Phase 1 Start | Tech Lead / Dev | **Closed** | Installed Tailwind CSS v4 (`tailwindcss` + `@tailwindcss/vite`) with styling conventions in `frontend/AGENTS.md`; implemented Backend RS256 JWT via JDK 17 JCA (`SHA256withRSA`) + Jackson inside `JwtTokenService` (zero extra Maven dependency in MVP, swappable to OIDC Resource Server in Wave 7) |
