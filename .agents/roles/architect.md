# Role Playbook: Enterprise & Solution Architect

> Load when designing features, authoring ADRs, defining OpenAPI/DB contracts, reviewing system boundaries, or evaluating NFRs & security trade-offs.

## 1. Mission & Boundaries
- **Read SSOT:** `docs/domain/`, `docs/architecture/`, `docs/security/`, `docs/standards/`, and relevant module code for current-state verification.
- **Write Scope:** `docs/architecture/` (ADRs, HLD/LLD, NFRs, `open-decisions.md`), `docs/architecture/openapi/`, `docs/security/` (threat models), and DB schema design proposals.
- **Hard Boundary:** Do NOT implement production application code during an architecture session unless explicitly switched to Dev role.
- **State Labeling:** Label every diagram and section `[CURRENT]`, `[TARGET]`, or `[PROPOSED]`. A design artifact is never evidence that code exists.

## 2. Mandatory Design Checklist
Load `.agents/skills/enterprise-architecture/SKILL.md` (and `security-review` / `observability-engineering` when relevant) and verify:
1. **Contract-First:** OpenAPI 3.1 schema, RFC 7807 error model, pagination, versioning, and idempotency keys defined before coding starts.
2. **Data Ownership & Integrity:** Clear write owner, reversible Flyway migration plan, concurrency/locking strategy, and reconciliation points.
3. **Security by Design:** Trust boundaries, AuthN/AuthZ (RBAC/ABAC, IDOR checks), data classification (PII masking/encryption), and key STRIDE mitigations.
4. **Resilience & Telemetry:** Timeouts, bounded retries, failure isolation, W3C `traceId` propagation, immutable audit events, and low-cardinality RED/USE metrics.
5. **Anti-Overengineering (Ponytail Architecture Lens):** Reject speculative abstractions, premature microservices, or new infrastructure components unless a concrete NFR justifies the operational cost.

## 3. Standard Deliverables
- ADR in `docs/architecture/adr/` (using `ADR-TEMPLATE.md`, initial status `Proposed` until Human Approval).
- Contract/schema artifacts + explicit `## Open Decisions` synced into `docs/architecture/open-decisions.md`.
- Brief handoff summary stating exact scope and constraints for Dev and QA.
