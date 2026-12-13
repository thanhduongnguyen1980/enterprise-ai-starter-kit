# Optional Workflow: Role-Based Cross-Agent Review & Handoff

> **Opt-In Protocol** — Do NOT load during normal single-agent coding. Load ONLY when running structured multi-agent execution (e.g., Author Agent -> Reviewer/Auditor Agent -> Human Gate).

## 1. Tool-Agnostic Role Separation
Separate execution by **Role**, never by hardcoded vendor names:
- **Author Agent** (Role: `dev.md` or `architect.md`): Produces artifacts + verification evidence.
- **Reviewer / Auditor Agent** (Role: `architect.md`, `qa-test.md`, or `security-review`): Reviews diff independently in read-only mode (or isolated test branch) and produces severity-graded findings + a Ponytail delete-list.
- **Human Gate:** Approves architectural shifts, contract changes, merges, and escalations.

## 2. Git & Concurrency Guardrails
- **Dirty Tree Guard:** Run `git status --short` before starting; STOP if unrelated uncommitted changes exist.
- **Single-Writer Rule:** Only one agent writes to a working tree at a time. Parallel work MUST use isolated `git worktree` branches.
- **Zero Secrets in Handoffs:** Never write credentials, tokens, or real PII into handoff artifacts.

## 3. Handoff Sequence & Loop Breaker
Store active handoff files under `.agents/handoffs/active/<task-id>/` (gitignored):
1. Author completes work -> writes `01-dev-handoff.md` (from `.agents/workflows/templates/01-dev-handoff.md`).
2. Reviewer audits against SSOT -> writes `02-review-findings.md` (from `.agents/workflows/templates/02-review-findings.md`).
3. **Loop Breaker:** Maximum **2** remediation rounds (`Author <-> Reviewer`).
   - If `BLOCKER` or `MAJOR` items remain after Round 2, **STOP immediately** and generate `03-escalation.md` for Human Gate decision.
