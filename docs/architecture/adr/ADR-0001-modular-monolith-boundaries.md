# ADR-0001: Modular Monolith with Strict Vertical Module Boundaries

- **Status:** `Approved`
- **Date:** `2026-12-14`
- **Owner:** `Software Architect`
- **State Label:** `[TARGET]`

## 1. Context & Problem Statement
The Treasury FX Engine (`TFX`) must manage authentication/sessions, reference data, FX Spot deals, pre-trade limit hooks, idempotency, outbox events, and immutable audit trails while preparing for future waves (Limits Wave 2B, Settlement/ISO 20022 Wave 3, GL/EOD Wave 4, Risk Wave 5). Premature microservice splitting at bootstrap stage adds distributed transaction, deployment, and local-workstation overhead.

## 2. Decision Drivers (NFRs & Constraints)
- **Security / Compliance:** ISO/IEC 27001, Desk-scoped Anti-IDOR, Maker-Checker SoD, append-only audit trail.
- **Data Integrity / Consistency:** Single local ACID PostgreSQL transaction covering FX deal state, cashflows, idempotency record, outbox event, and audit event.
- **Performance / Operability:** Single deployable unit under local `-Xmx2g` JVM constraint, clean extraction path for future waves.

## 3. Options Considered
### Option 1: Modular Monolith (Vertical Feature Packages + Logical DB Ownership)
- **Pros:** Local ACID transactions across deal + idempotency + outbox + audit; low operational overhead; fast CI/local development; preserves module boundaries for future extraction.
- **Cons / Risks:** Requires strict code-review/package-boundary discipline so modules do not reach directly into another module's repositories.

### Option 2: Early Microservices (Separate Auth, RefData, Limit, Trade, Audit Services)
- **Pros:** Independent deployment and scaling per service from day one.
- **Cons / Risks:** Requires distributed sagas, service mesh/mTLS setup, message broker infrastructure, and heavier local dev environment before any traffic justifies it.

## 4. Decision
Adopt **Option 1 (Modular Monolith)** on Java 17 / Spring Boot 3.x / PostgreSQL 16 under `com.enterprise.tfx` with vertical packages (`common`, `auth`, `referencedata`, `limit`, `fxdeal`, `audit`) following `backend/AGENTS.md`. Each module owns writes to its tables exclusively and communicates cross-module through Application Services/Ports or `outbox_events`.

## 5. Consequences & Migration Plan
- **Trade-offs:** Defer physical service extraction until concrete NFR triggers (e.g., isolated Payment Zone in Wave 3 or compute-intensive Risk Engine in Wave 5).
- **Rollback / Compatibility:** Low risk; internal package ports (`CurrentUserProvider`, `PreTradeLimitPort`) allow extracting a module behind HTTP/messaging without rewriting `fxdeal` domain logic.
- **Follow-up tasks:** Bootstrap `backend/` package structure in Phase 0; enforce layering in code review and tests.
