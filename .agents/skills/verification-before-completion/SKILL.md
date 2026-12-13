---
name: verification-before-completion
description: Evidence gate before declaring any coding, review, or architecture task complete. Prevents unverified pass claims and hidden regressions.
---

# Verification Before Completion

> No claim without evidence. If you did not run it in this session, say so explicitly.

## Mandatory Pre-Finish Checklist
1. **Diff Inspection:** Review `git status --short` and `git diff --stat` to confirm only intended files changed and no debug logs, secrets, or snapshot noise crept in.
2. **Execute Narrowest Relevant Checks:** Run the exact compile, lint, typecheck, and unit/regression tests for touched modules (respecting `.agents/local-env.md`).
3. **Inspect Actual Output:** Confirm exit code `0` and check that tests actually executed (not 0 tests discovered or `continue-on-error` masked in CI).
4. **Contract & Doc Sync:** Confirm OpenAPI/generated clients and affected SSOT docs are synchronized (or note why no doc change is needed).
5. **Honest Reporting:** Report exact commands run, pass/fail counts, and explicitly list anything skipped (e.g., E2E or Docker-backed tests not run locally).
