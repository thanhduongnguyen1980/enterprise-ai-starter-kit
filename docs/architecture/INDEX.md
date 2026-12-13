# Architecture SSOT Index (`docs/architecture/`)

> Consult before changing system boundaries, API contracts, data ownership, or non-functional properties.

- **Current Delivery Status (`[CURRENT]`):** **Phase 0 Completed** (SSOT synced, OpenAPI 3.1 locked, Backend Spring Boot 3.4.5 / Java 17 & Frontend React 18 / TS 5 scaffolded and verified; ready for **Phase 1: Auth & Immutable Audit**). See [../HANDOFF.md](../HANDOFF.md).
- **Open Decisions Tracker:** [open-decisions.md](./open-decisions.md)
- **Templates:** [ADR-TEMPLATE.md](./ADR-TEMPLATE.md) | [NFR-TEMPLATE.md](./NFR-TEMPLATE.md)
- **OpenAPI Specifications (`[CURRENT]`):**
  - [tfx-v1.yaml](./openapi/tfx-v1.yaml) — Contract-First OpenAPI 3.1 specification (auto-generates `frontend/src/api/generated/tfx-v1.d.ts`)
- **Approved ADRs (`adr/`):**
  - [ADR-0001](./adr/ADR-0001-modular-monolith-boundaries.md) — Modular Monolith with Strict Vertical Module Boundaries
  - [ADR-0002](./adr/ADR-0002-mvp-built-in-auth-oidc-ready.md) — MVP Built-in Auth (RS256 RAM JWT + Rotating HttpOnly Refresh Cookie) Ready for OIDC
  - [ADR-0003](./adr/ADR-0003-fx-lifecycle-maker-checker-stp.md) — FX Spot Lifecycle Separation, Default 4-Eyes Maker-Checker & Configurable STP
  - [ADR-0004](./adr/ADR-0004-pre-trade-limit-port-deferred-wave-2b.md) — Architecture-Ready Pre-Trade Limit Port (Deferred Engine to Wave 2B)
  - [ADR-0005](./adr/ADR-0005-postgres-idempotency-and-outbox.md) — PostgreSQL-Backed Idempotency Store and Transactional Outbox
  - [ADR-0006](./adr/ADR-0006-contract-first-openapi-rfc7807.md) — Contract-First OpenAPI 3.1, RFC 7807 Errors & Local-First Deployment
