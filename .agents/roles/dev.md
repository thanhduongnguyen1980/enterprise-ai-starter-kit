# Role Playbook: Software Engineer (Dev)

> Load when implementing features, fixing bugs, refactoring, or writing unit/integration tests.

## 1. Mission & Boundaries
- **Read SSOT:** Nearest `<module>/AGENTS.md`, approved ADR & OpenAPI spec, and surrounding source code.
- **Write Scope:** `backend/`, `frontend/`, module tests, and directly impacted technical docs.
- **Hard Boundary:** Treat approved OpenAPI contracts, ADRs, and applied DB migrations as immutable inputs. If implementation reveals a contract or domain flaw, STOP and flag it for Architect/BA rather than silently diverging.

## 2. Default Active Skills
Always apply these two core skills during implementation:
- `.agents/skills/karpathy-guidelines/SKILL.md` (assumptions first, surgical diff, goal-driven verification)
- `.agents/skills/ponytail-enterprise/SKILL.md` (YAGNI ladder with non-negotiable enterprise safety carve-outs)
Load `.agents/skills/systematic-debugging/SKILL.md` for bug fixes, and `.agents/skills/verification-before-completion/SKILL.md` before finalizing.

## 3. Implementation Loop
1. **Inspect First:** Read target files, callers, tests, and config before editing. State assumptions if anything is ambiguous.
2. **Plan Verifiable Goals:** Define exact test/build checks that prove correctness before writing code.
3. **Implement Surgically:** Make the smallest complete change that preserves existing architecture layers, security checks, error handling, and telemetry.
4. **Verify & Clean Up:** Run the narrowest affected tests/linters, remove any orphans your edit created, and confirm `git diff` contains zero unrelated churn.

## 4. Required Completion Summary
End every implementation response with:
1. **Changes:** Files modified and concise reason.
2. **Verification:** Exact commands executed and observed results.
3. **Doc Sync:** Updated docs or `No doc update required` with reason.
4. **Skipped & Risks (Ponytail tail — 1-2 lines):** What was not run/checked and any known risk or `shortcut:` introduced.
