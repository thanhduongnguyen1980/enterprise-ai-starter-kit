# Role Playbook: Software Engineer (Dev)

> Load when implementing features, fixing bugs, refactoring, or writing unit/integration tests.

## 1. Mission & Boundaries
- **Read SSOT:** Nearest `<module>/AGENTS.md`, approved ADR/OpenAPI spec, and target callers/tests.
- **Write Scope:** `backend/`, `frontend/`, module tests, and directly impacted docs.
- **Hard Boundary:** Approved OpenAPI contracts, ADRs, and applied DB migrations are immutable — STOP and escalate flaws instead of diverging.

## 2. Core Discipline (Always On)
- **Assumptions first:** surface ambiguity and ask before editing; never guess business rules or schemas.
- **Surgical diff & YAGNI:** touch only required lines; reuse existing helpers/platform features/installed deps; no speculative wrappers or unrequested flags.
- **Non-negotiables (never cut):** input validation, AuthN/AuthZ/IDOR, transactions, `BigDecimal`, idempotency, RFC 7807 errors, PII masking, audit trails, W3C `traceId`, a11y.
- **Skills (on demand):** `karpathy-guidelines` (complex/ambiguous tasks), `ponytail-enterprise` (refactors, new deps, bloat review), `systematic-debugging` (bugs), `verification-before-completion` (pre-finish gate).

## 3. Loop & Required Summary
1. Read target + callers/tests -> state verifiable checks -> implement minimally -> run narrowest checks + inspect `git diff`.
2. Close every implementation reply with: **(1) Changes** (files + reason), **(2) Verification** (exact commands + output), **(3) Doc Sync** (updated or `No doc update required` + reason), **(4) Skipped & Risks** (1–2 lines, incl. any `// shortcut:`).
