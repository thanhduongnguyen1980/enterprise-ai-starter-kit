# Enterprise AI Engineering Starter Kit (`v2.0`)

A reusable, low-token, **Git-template-ready** enterprise repository starter kit engineered for **Java 17 / Spring Boot 3.x / PostgreSQL / Flyway / React 18 + TypeScript / OpenTelemetry** with disciplined AI agent workflows.

## Architecture & What's New in `v2.0` (47 Files)

1. **Zero Instruction Dilution (3-Tier Progressive Disclosure):**
   - **Tier 1 (`AGENTS.md`, ≤ 50 lines, ~550 tokens):** Universal repo constitution — immutable priorities, trigger-based lazy SSOT routing, and Human Approval Gates. No vendor lock-in.
   - **Tier 2 (`backend/AGENTS.md`, `frontend/AGENTS.md` — Upgraded in v2):** High-density executable coding playbooks with concrete vertical package/folder layouts, Java 17/Spring Boot 3.x & React/TS/Vitest patterns, and Do/Don't tables blocking common LLM mistakes.
   - **Tier 3 (`.agents/`, `docs/`):** Role playbooks (`BA`, `Architect`, `Dev`, `QA`), modular `SKILL.md` library (`karpathy-guidelines`, `ponytail-enterprise`, `systematic-debugging`, `verification-before-completion`, `enterprise-architecture`, `security-review`, `observability-engineering`), opt-in cross-review workflow + handoff templates, and 5 SSOT doc domains with concrete executable schemas (RFC 7807 JSON, Pagination Envelope, PostgreSQL/Flyway types, JSON log shape, Micrometer cardinality guardrails, and append-only `audit_events` DDL).
2. **Deterministic Auto-Loading + Tool-Agnostic Core:**
   - Thin adapters (`CLAUDE.md`, `.github/copilot-instructions.md`, `.antigravity/instructions.md`) point to `AGENTS.md`.
   - **New in v2:** `.github/instructions/backend.instructions.md` (`applyTo: "backend/**"`) and `frontend.instructions.md` (`applyTo: "frontend/**"`) guarantee deterministic rule loading in GitHub Copilot.
3. **Enterprise Safety Meets Code Minimalism:**
   - Fuses **Karpathy Guidelines** (assumptions first, surgical diffs, goal-driven verification) with **Ponytail Enterprise** (YAGNI decision ladder + non-negotiable carve-outs for security, AuthZ/IDOR, data integrity, idempotency, and audit trails).

## Setting Up as a Master Git Template Repository

```bash
git init -b main
git add .
git commit -m "chore: initialize enterprise AI engineering starter kit v2.0"
git remote add origin <your-git-template-repo-url>
git push -u origin main
```
*(In GitHub / GitLab, mark this repository as a **Template Repository** so every new project starts from a clean copy.)*

## Quickstart After Cloning for a New Project

### Windows (PowerShell)
```powershell
.\scripts\init-project.ps1 -ProjectName "Treasury FX Engine" -ProjectCode "TFX"
```

### Linux / macOS
```bash
./scripts/init-project.sh "Treasury FX Engine" "TFX"
```

Then:
1. Verify `project-profile.yaml` (`base_package`, compliance flags, `maker_checker_required`).
2. Edit `.agents/local-env.md` (gitignored) with your workstation RAM/Docker limits.
3. Place OpenAPI 3.1 specs in `docs/architecture/openapi/` and ADRs in `docs/architecture/adr/`.

## Recommended Operating Prompts

- **Architecture Session:** *"Load `.agents/roles/architect.md` and `docs/standards/api-and-db-standards.md`. Design feature X from `docs/domain/<spec>.md`. Produce a Proposed ADR and OpenAPI 3.1 YAML; stop for approval."*
- **Backend Dev Session:** *"Load `.agents/roles/dev.md` and `backend/AGENTS.md`. Implement `<endpoint>` strictly per approved OpenAPI & ADR. Follow Karpathy + Ponytail Enterprise and report exact verification commands."*
- **Independent Cross-Review:** *"Load `.agents/workflows/cross-review.md` and `.agents/roles/qa-test.md` (or `.agents/roles/architect.md`). Review the current git diff in read-only mode and output `02-review-findings.md` including a Ponytail delete-list."*
