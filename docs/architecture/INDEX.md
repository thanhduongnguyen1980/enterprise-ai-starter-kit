# Architecture SSOT Index (`docs/architecture/`)

> Consult before changing system boundaries, API contracts, data ownership, or non-functional properties.

- **Current Delivery Status (`[CURRENT]`):** **Phases 1–4 + Wave 2B Counterparty Limit Engine & Management API/UI (`V1..V13`) + Wave 3A Scheduled Idempotency Purge & Outbox Relay (`common/idempotency`, `common/outbox`, relay disabled by default), Dynamic RBAC (`ADR-0007` Model 1), `desks` Ownership (`ADR-0008`), `BigDecimal` End-to-End String Contract, CI/CD Hardening & Fluent 2 + Tailwind v4 UI Completed**. See [../SESSION_HANDOFF.md](../SESSION_HANDOFF.md).
- **Module & Layer Dependency Matrix (`[CURRENT]`):** [module-dependency-matrix.md](./module-dependency-matrix.md) *(enforced by `ArchitectureBoundaryTest`)*
- **Open Decisions Tracker:** [open-decisions.md](./open-decisions.md)
- **Templates:** [ADR-TEMPLATE.md](./ADR-TEMPLATE.md) | [NFR-TEMPLATE.md](./NFR-TEMPLATE.md) | [RFC-TEMPLATE.md](./rfc/RFC-TEMPLATE.md)
- **Cross-Team Interface RFCs (`rfc/`):** [rfc/INDEX.md](./rfc/INDEX.md) — External integration contracts (REST / Event / Hybrid) for Wave 3B+ (Settlement/SSI/ISO 20022, OIDC IdP, external brokers)
- **OpenAPI Specifications (`[CURRENT]`):**
  - [tfx-v1.yaml](./openapi/tfx-v1.yaml) — Contract-First OpenAPI 3.1 specification (auto-generates `frontend/src/api/generated/tfx-v1.d.ts`)
- **Approved ADRs (`adr/`):**
  - [ADR-0001](./adr/ADR-0001-modular-monolith-boundaries.md) — Modular Monolith with Strict Vertical Module Boundaries
  - [ADR-0002](./adr/ADR-0002-mvp-built-in-auth-oidc-ready.md) — MVP Built-in Auth (RS256 RAM JWT + Rotating HttpOnly Refresh Cookie) Ready for OIDC
  - [ADR-0003](./adr/ADR-0003-fx-lifecycle-maker-checker-stp.md) — FX Spot Lifecycle Separation, Default 4-Eyes Maker-Checker & Configurable STP
  - [ADR-0004](./adr/ADR-0004-pre-trade-limit-port-deferred-wave-2b.md) — Architecture-Ready Pre-Trade Limit Port (Deferred Engine to Wave 2B)
  - [ADR-0005](./adr/ADR-0005-postgres-idempotency-and-outbox.md) — PostgreSQL-Backed Idempotency Store and Transactional Outbox
  - [ADR-0006](./adr/ADR-0006-contract-first-openapi-rfc7807.md) — Contract-First OpenAPI 3.1, RFC 7807 Errors & Local-First Deployment
  - [ADR-0007](./adr/ADR-0007-dynamic-rbac-permission-governance.md) — Dynamic DB-Backed RBAC, Role Lifecycle & Standardized Permission Catalog (`Approved`)
  - [ADR-0008](./adr/ADR-0008-desks-ownership-and-scope-isolation.md) — `desks` Ownership and Desk-Scoped Data Isolation Boundary (`Accepted`)
