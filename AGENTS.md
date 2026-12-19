# Repository Engineering Constitution (`AGENTS.md`)

> **Tier 1 Universal Entrypoint (Reusable)** — Applies to all humans and AI agents. Keep ≤ 60 lines.
> Project specifics live in `project-profile.yaml`. Module playbooks live in `<module>/AGENTS.md`. Role playbooks live in `.agents/roles/`.

## 1. Immutable Priority Order
1. **Security & Compliance** (zero secrets/PII leaks, least privilege, deny-by-default AuthZ, auditability)
2. **Data Integrity & Business Correctness** (transactional safety, exact calculations, idempotency)
3. **Reliability & Observability** (timeouts, structured logs, W3C trace propagation, low-cardinality metrics)
4. **Maintainability & Minimal Blast Radius** (smallest working diff, reuse before building)

## 2. Trigger-Based SSOT Routing (Lazy Load — Do NOT Preload All Docs)
Consult ONLY the matching index/file when your task touches that domain:
- **Project Identity, Stack & Active Governance:** `project-profile.yaml` (read once per session)
- **Active Session State & Carry-Over:** `docs/SESSION_HANDOFF.md` (read once at session start)
- **Local Machine Limits:** `.agents/local-env.md` (if present — respect RAM, Docker & concurrency caps)
- **Domain & Business Rules:** `docs/domain/INDEX.md`
- **Architecture, ADRs, OpenAPI & Dependencies:** `docs/architecture/INDEX.md`
- **Security, PII Classification, RBAC & Threat Models:** `docs/security/INDEX.md`
- **API, DB, Telemetry & Testing Standards:** `docs/standards/INDEX.md`
- **Operations, Runbooks & CI/CD:** `docs/operations/INDEX.md` and `.github/workflows/`

## 3. Role & Skill Routing (Load On Demand)
- **Roles:** `.agents/roles/{ba,architect,dev,qa-test}.md` — load ONLY the active role for the current task.
- **Skills:** `.agents/skills/<skill>/SKILL.md` — load only when triggered:
  - Module Patterns: `backend-patterns` (when editing `backend/`), `frontend-patterns` (when editing `frontend/`)
  - Coding / Refactoring: `karpathy-guidelines`, `ponytail-enterprise`
  - Bug Fixing: `systematic-debugging`
  - Architecture / API / DB Design: `enterprise-architecture`
  - Security / Auth / PII: `security-review`
  - Logging / Tracing / Metrics / Audit: `observability-engineering`
  - Before Declaring Done: `verification-before-completion`
- **Multi-Agent Cross-Review:** Load `.agents/workflows/cross-review.md` ONLY when running formal cross-agent review or handoff.

## 4. Universal Execution Guardrails
- **Nearest Context & Manifests Win:** Read the closest `<module>/AGENTS.md` and treat actual build/CI manifests (`pom.xml`, `package.json`, `.github/workflows/`) and source/tests as authoritative over copied command lists or stale docs.
- **Current vs. Target Discipline:** Verify that types/APIs in `[TARGET]` architecture docs actually exist in code before relying on them.
- **No Speculation:** Never invent business rules, API schemas, or data relationships. Surface ambiguity and ask.
- **Git Hygiene:** Run `git status --short` before edits; never modify or revert unrelated uncommitted changes.
- **Truthful Verification:** Run the narrowest relevant checks and report exact commands and observed output. Never claim a check passed without executing it or if CI allows it to fail.
- **Architectural & Governance Boundaries:** Respect `docs/architecture/module-dependency-matrix.md` and active governance policies referenced in `project-profile.yaml` (`active_governance`).
- **Doc Sync:** When changing public APIs, behavior, dependencies, or CI workflows, update the matching SSOT doc (or state `No doc update required` with reason).
- **Plan Before Feature Work:** For new features or cross-module/API/DB changes, share a concise plan and confirm before editing.

## 5. Mandatory Human Approval Gates
PAUSE and obtain explicit human confirmation before:
- Altering approved ADRs, published OpenAPI contracts, applied DB migrations, or security/RBAC governance policies.
- Adding new third-party dependencies, external integrations, or weakening any compliance/architecture guard.
- Running destructive commands, committing, pushing, merging PRs, or touching staging/production environments.
