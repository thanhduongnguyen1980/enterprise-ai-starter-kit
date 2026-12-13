# ADR-0006: Contract-First OpenAPI 3.1, RFC 7807 Errors & Local-First Deployment

- **Status:** `Approved`
- **Date:** `2026-12-14`
- **Owner:** `Software Architect`
- **State Label:** `[TARGET]`

## 1. Context & Problem Statement
Backend (Java 17 / Spring Boot 3.x) and Frontend (React 18 / TypeScript 5) need a single authoritative API contract (`api_client_mode: generated-from-openapi`), deterministic error parsing, and safe financial precision on the wire without cloud write-path dependencies.

## 2. Decision Drivers (NFRs & Constraints)
- **Standards Compliance:** `docs/standards/api-and-db-standards.md`, `frontend/AGENTS.md` (auto-generated client, string money/rates, RFC 7807 with `traceId`).
- **Compliance & Residency:** ISO/IEC 27001 & NHNN controls (`PCI-DSS` removed); critical transactional write path remains local/on-prem (AWS Hybrid deferred to Wave 7).

## 3. Options Considered
### Option 1: Contract-First `docs/architecture/openapi/tfx-v1.yaml` + RFC 7807 + Local-First Plane
- **Pros:** Frontend types generated directly from reviewed YAML; consistent `application/problem+json` with `errorCode` and `traceId`; zero cloud dependency on critical path.
- **Cons / Risks:** Requires updating OpenAPI spec before modifying controller signatures.

### Option 2: Code-First Springdoc Generation
- **Pros:** Less upfront YAML authoring.
- **Cons / Risks:** Violates `project-profile.yaml` Contract-First standard and invites silent FE/BE drift.

## 4. Decision
Adopt **Option 1**: maintain `docs/architecture/openapi/tfx-v1.yaml` as the SSOT contract, return RFC 7807 `ProblemDetail` for all `4xx`/`5xx` errors, serialize monetary amounts and FX rates strictly as JSON strings, and deploy on-prem/local-first for MVP.

## 5. Consequences & Migration Plan
- **Follow-up tasks:** Author `docs/architecture/openapi/tfx-v1.yaml`, configure `frontend` OpenAPI TypeScript generator, and verify RFC 7807 handling in Phase 0.
