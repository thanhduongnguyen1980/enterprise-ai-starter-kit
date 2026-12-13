---
name: enterprise-architecture
description: Practical enterprise and solution architecture playbook for ADRs, C4/HLD/LLD designs, contract-first OpenAPI, data ownership, and NFR trade-offs.
---

# Enterprise & Solution Architecture Skill

## 1. Architecture Principles
- **Explicit State Labels:** Mark every section `[CURRENT]`, `[TARGET]`, or `[PROPOSED]`.
- **Contract-First:** Lock API boundaries (OpenAPI 3.1, RFC 7807 errors, idempotency) and data ownership before parallel backend/frontend work.
- **Reversibility & Simplicity:** Prefer modular monolith boundaries over premature distributed services; justify every queue, cache, or external broker with a concrete NFR.

## 2. ADR Authoring Rules
Create an ADR (`docs/architecture/adr/ADR-XXXX-title.md`) whenever a decision affects:
- System boundaries, data ownership, or persistence technology
- Public API contracts, authentication/authorization flows, or security controls
- Cross-cutting resilience, observability, or third-party dependencies

Every ADR must include: **Context**, **Decision Drivers (NFRs)**, **Options Considered (min 2 with trade-offs)**, **Decision**, **Consequences & Risks**, and **Status** (`Proposed` -> `Approved` via Human Gate).

## 3. HLD / LLD Review Lenses
Before approving a design, check:
1. **Failure Modes:** What happens when each downstream dependency times out, returns 5xx, or delivers duplicate messages?
2. **Data Integrity:** How are partial failures reconciled? Where are transaction boundaries and locks?
3. **Security & Compliance:** Trust boundaries, least privilege, data classification, and auditability.
4. **Operability:** Health probes, rollback path (backward-compatible expand-and-contract DB migrations), and key alerts.
