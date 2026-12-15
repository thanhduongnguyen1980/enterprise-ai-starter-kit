# Repository Engineering Constitution (`AGENTS.md`)

> **Tier 1 Universal Entrypoint** — Applies to all humans and AI agents. Keep ≤ 65 lines.
> Module specifics live in the nearest `<module>/AGENTS.md`. Role playbooks live in `.agents/roles/`.

## 1. Immutable Priority Order
1. **Security & Compliance** (zero secrets/PII leaks, least privilege, auditability)
2. **Data Integrity & Business Correctness** (transactional safety, exact calculations)
3. **Reliability & Observability** (timeouts, idempotency, structured logs, W3C trace propagation)
4. **Maintainability & Minimal Blast Radius** (smallest working diff, reuse before building)

## 2. Trigger-Based SSOT Routing (Lazy Load — Do NOT Preload All Docs)
Consult ONLY the matching index/file when your task touches that domain:
- **Project Identity & Active Stack:** `project-profile.yaml` (read once per session)
- **Local Machine Limits:** `.agents/local-env.md` (if present — respect RAM, Docker & concurrency caps)
- **Domain & Business Rules:** `docs/domain/INDEX.md`
- **Architecture, ADRs, NFRs & Open Decisions:** `docs/architecture/INDEX.md` and `docs/refactoring/TARGET_ARCHITECTURE.md`
- **Security, PII Classification & Threat Models:** `docs/security/INDEX.md`
- **API, DB, Coding, Telemetry & Testing Standards:** `docs/standards/INDEX.md`
- **Operations, Runbooks & CI/CD:** `docs/operations/INDEX.md` and `.github/workflows/`

## 3. Role & Skill Routing (Load On Demand)
- **Roles:** `.agents/roles/{ba,architect,dev,qa-test}.md` — load ONLY the active role for the current task.
- **Skills:** `.agents/skills/<skill>/SKILL.md` — load only when triggered:
  - Coding / Refactoring: `karpathy-guidelines`, `ponytail-enterprise`
  - Bug Fixing: `systematic-debugging`
  - Architecture / API / DB Design: `enterprise-architecture`
  - Security / Auth / PII: `security-review`
  - Logging / Tracing / Metrics / Audit: `observability-engineering`
  - Before Declaring Done: `verification-before-completion`
- **Multi-Agent Cross-Review:** Load `.agents/workflows/cross-review.md` ONLY when running formal cross-agent review or handoff.

## 4. Universal Execution Guardrails
- **Nearest Context Wins:** Read the closest `<module>/AGENTS.md` and actual build/CI manifests (`pom.xml`, `package.json`, `.github/workflows/`) rather than guessing commands.
- **No Speculation:** Never invent business rules, API schemas, or data relationships. Surface ambiguity and ask.
- **Git Hygiene:** Run `git status --short` before edits; never modify or revert unrelated uncommitted changes.
- **Truthful Verification:** Run the narrowest relevant checks and report exact commands and observed output. Never claim a check passed without executing it.
- **Architectural Boundaries:** Respect module boundaries and dependency rules in `docs/refactoring/MODULE_DEPENDENCY_MATRIX.md`; never alter architecture layers, module ownership, or cross-module boundaries without an approved ADR.
- **RBAC & SoD Governance:** Follow `docs/architecture/adr/ADR-0007-dynamic-rbac-permission-governance.md`, `docs/security/rbac-permission-catalog.md`, and `docs/security/rbac-security-governance.md`; enforce server-side deny-by-default authorization, Permission-Level SoD, immutable audit trails, and zero hardcoded ad-hoc authorities outside the approved catalog.
- **Doc Sync:** When changing public APIs, behavior, dependencies, or CI workflows, update the matching SSOT doc (or state `No doc update required` with reason).

## 5. Mandatory Human Approval Gates
PAUSE and obtain explicit human confirmation before:
- Altering approved ADRs, published OpenAPI contracts, applied DB migrations, or security policies.
- Modifying the RBAC Permission Catalog, relaxing SoD or protected-role rules (`SYSTEM_ADMIN`/`AUDITOR`), or switching RBAC change governance between Single-Admin (Model 1) and Maker-Checker (Model 2).
- Adding new third-party dependencies, external integrations, or weakening any compliance control.
- Running destructive commands, committing, pushing, merging PRs, or touching staging/production environments.
