# Repository Constitution (`AGENTS.md`)

> Tier 1 universal entrypoint (<= 60 lines). Project specifics: `project-profile.yaml`. Module playbooks: `<module>/AGENTS.md`.

## 1. Priority Order
1. **Security & Compliance:** zero secrets/PII leaks, least privilege, deny-by-default AuthZ, auditability.
2. **Data Integrity & Correctness:** transactional safety, exact math, idempotency.
3. **Reliability & Observability:** timeouts, structured logs, W3C trace propagation, low-cardinality metrics.
4. **Maintainability & Minimal Blast Radius:** smallest working diff, reuse first.

## 2. Lazy-Load SSOT Routing
Read ONLY matching files for the task (do NOT preload `docs/`):
- **Session start (once):** `project-profile.yaml`, `docs/SESSION_HANDOFF.md`, `.agents/local-env.md` (if present).
- **Domain:** `docs/domain/INDEX.md` | **Architecture/ADR/OpenAPI:** `docs/architecture/INDEX.md`
- **Security/RBAC/PII:** `docs/security/INDEX.md` | **API/DB/Telemetry/Tests:** `docs/standards/INDEX.md`
- **Ops/CI:** `docs/operations/INDEX.md`, `.github/workflows/`

## 3. Roles, Skills & Workflows (On Demand)
- **Roles (load 1):** `.agents/roles/{ba,architect,dev,qa-test}.md`
- **Skills (`.agents/skills/<name>/SKILL.md`):** `backend-patterns` (`backend/`), `frontend-patterns` (`frontend/`), `karpathy-guidelines` (coding), `ponytail-enterprise` (refactor/deps/bloat review), `systematic-debugging` (bugs), `enterprise-architecture` (ADR/API/DB design), `security-review` (Auth/PII/OWASP), `observability-engineering` (logs/traces/metrics/audit), `verification-before-completion` (pre-finish gate), `pr-comment-resolver` (PR review feedback), `dependency-triage` (bot/dep PRs), `repo-audit` (security/deps/hygiene audit).
- **Cross-review (opt-in):** `.agents/workflows/cross-review.md`

## 4. Execution Guardrails
- **Manifests win:** nearest `<module>/AGENTS.md`, `pom.xml`, `package.json`, `.github/workflows/`, and source/tests override stale docs.
- **Current vs. Target:** verify `[TARGET]` types/APIs exist in code before relying on them.
- **No speculation:** never invent business rules, schemas, or relations; ask when ambiguous.
- **Git hygiene:** run `git status --short` first; never touch unrelated uncommitted changes.
- **Truthful verification:** run narrowest checks; report exact commands and outputs; never mask failures.
- **Boundaries:** obey `docs/architecture/module-dependency-matrix.md` and `project-profile.yaml` (`active_governance`).
- **Doc sync:** update matching SSOT doc on API/behavior/dep/CI changes (or state `No doc update required` + reason).
- **Plan first:** for new features or cross-module/API/DB changes, share a short plan and confirm before editing.

## 5. Mandatory Human Approval Gates
PAUSE and get explicit human approval before:
- Editing approved ADRs, published OpenAPI contracts, applied DB migrations, or security/RBAC policies.
- Adding third-party dependencies, external integrations, or weakening compliance/architecture guards.
- Destructive commands, committing, pushing, merging PRs, or touching staging/production.
