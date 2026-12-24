---
name: pr-comment-resolver
description: Fetch, validate, and address GitHub pull request review comments safely without auto-committing or pushing. Load on demand when resolving PR review feedback.
---

# PR Comment Resolver (`pr-comment-resolver`)

Structured workflow for handling pull request review comments while strictly obeying [AGENTS.md](../../../AGENTS.md) §5 (**Human Approval Gates**).

> **Hard Gate:** Do **NOT** run `git commit`, `git push`, `gh api .../replies`, or resolve/merge actions unless the user explicitly instructs you to perform those remote/git-write operations.

## 1. Identify PR & Retrieve Comments

1. Check local workspace hygiene first:
   ```powershell
   git status --short
   git branch --show-current
   ```
   Stop and warn the user if unrelated uncommitted changes exist.
2. Query unresolved review comments via GitHub CLI (`gh`) or configured GitHub MCP tools:
   ```powershell
   gh pr view --json number,url,headRefName
   gh api repos/<owner>/<repo>/pulls/<PR_NUMBER>/comments
   ```
3. Record each comment's `id`, `path`, `line`, `body`, and resolved status. If 0 unresolved comments remain, report that clearly and stop.

## 2. Validate Before Editing

For every unresolved comment, read the surrounding code and classify it:

- **Valid & actionable:** Genuine bug, contract mismatch, security/AuthZ gap, or convention violation.
- **Already addressed:** Fixed in a later commit.
- **Invalid / conflicts with SSOT:** Contradicts an approved ADR, `tfx-v1.yaml`, or `<module>/AGENTS.md` (flag with exact citation instead of blindly applying).
- **Duplicate:** Covered by another comment.

## 3. Apply Fixes & Verify Locally

Apply valid edits using the smallest working diff (no unrelated refactors). Respect `.agents/local-env.md` (`-Xmx2g`, **do not run backend and frontend full suites concurrently**):

- **Backend (`backend/`):**
  ```powershell
  # Narrow verification
  .\mvnw.cmd -B -o -pl backend test "-Dtest=AffectedClassTest"
  # Architecture & JPQL guards (always run if boundaries or queries changed)
  .\mvnw.cmd -B -o -pl backend test "-Dtest=ArchitectureBoundaryTest,RepositoryJpqlContractTest"
  # Full backend suite (when 3+ files or cross-layer code changed)
  .\mvnw.cmd -B -o -pl backend test
  ```
- **Frontend (`frontend/`):**
  ```powershell
  npm --prefix frontend run typecheck
  npm --prefix frontend run lint
  npm --prefix frontend run test -- src/features/<feature>/__tests__/<File>.test.tsx
  # Full suite + build (when multiple files or shared code changed)
  npm --prefix frontend run test
  npm --prefix frontend run build
  ```
- **If OpenAPI YAML changed:** Ask for Human Approval first (`AGENTS.md` §5), then regenerate `frontend/src/api/generated/tfx-v1.d.ts` via `npm --prefix frontend run generate:openapi`.

## 4. Summarize & Pause for Approval

Present a concise table of every comment:

| Comment ID | Path | Classification | Action Taken / Proposed Reply | Verification |
|---|---|---|---|---|

- List exact commands and results run (never mask skipped checks or failures).
- **Only after explicit user approval**, commit separately (`fix(<scope>): ...`), push, and post replies referencing the 7-character commit SHA.
