---
name: repo-audit
description: Read-only repository health audit covering security vulnerabilities, outdated dependencies, linter/static-analysis config hygiene, stale branches, and doc drift. Load on demand for maintenance reviews.
---

# Repository Health & Tech Debt Audit (`repo-audit`)

Read-only audit workflow aligned with [AGENTS.md](../../../AGENTS.md). Do **not** modify dependencies, lockfiles, configs, or delete branches without explicit Human Approval (`AGENTS.md` §5).

## 1. Security Vulnerabilities

- **Frontend (note: `ci.yml` marks `npm audit` `continue-on-error: true`):**
  ```powershell
  npm --prefix frontend audit --audit-level=moderate
  ```
  Report High/Critical issues separately from dev-only advisories.
- **Backend:**
  - Review `backend/pom.xml` (Spring Boot parent version, overrides, test/runtime scopes) for known advisories.
  - Check unused/undeclared deps (offline-safe once compiled; note Spring Boot starters may appear as false-positive "Unused declared"):
    ```powershell
    .\mvnw.cmd -B -o -pl backend dependency:analyze
    ```

## 2. Outdated Dependencies

- **Frontend:** `npm --prefix frontend outdated --depth=0`
  Focus on `react`, `vite`, `@fluentui/react-components`, `tailwindcss`, `typescript`, `vitest`, `openapi-typescript`.
- **Backend:** Check `spring-boot-starter-parent`, `testcontainers.version`, `spotbugs-maven-plugin`, and AWS/DB/OTel versions in `backend/pom.xml` (and `Dockerfile` pinned OTel agent version). Use `versions:display-dependency-updates` only if network access is approved.

## 3. Config, Static Analysis & Hygiene

- **Frontend ESLint 9 flat config:** Verify `frontend/eslint.config.js` (ignores `dist` and `src/api/generated`, enforces `@typescript-eslint/no-explicit-any: 'error'`), then run:
  ```powershell
  npm --prefix frontend run typecheck
  npm --prefix frontend run lint
  ```
- **Frontend overrides check:** If `frontend/package.json` contains `"overrides"`, inspect each entry with `npm --prefix frontend ls <pkg>` and flag entries that can be removed or pinned cleanly.
- **Backend SpotBugs (not executed by `ci.yml`, `failOnError=false`; first run needs online to cache plugin, add `-o` afterwards):**
  ```powershell
  .\mvnw.cmd -B -pl backend test-compile spotbugs:check
  ```
  Review `backend/spotbugs-include.xml` and `backend/spotbugs-exclude.xml` for overly broad exclusions.
- **OpenAPI drift check:** Verify `frontend/src/api/generated/tfx-v1.d.ts` matches `docs/architecture/openapi/tfx-v1.yaml` (check `git diff` after running `npm --prefix frontend run generate:openapi` only when approved/clean tree).

## 4. Branch, Repo & Doc Drift Hygiene

- **Working tree & stale branches:**
  ```powershell
  git status --short
  git for-each-ref --sort=-committerdate refs/remotes/origin --format="%(committerdate:short) %(authorname) %(refname:short)" | Select-Object -First 15
  ```
  Note merged or stale branches (> 30 days) for human cleanup.
- **Doc drift spot-check:** Verify `AGENTS.md` line budgets (`<= 60` root, `<= 55` module), `docs/SESSION_HANDOFF.md` (`<= 40` lines), and that `[CURRENT]` vs `[TARGET]` labels match live code and migrations.
- **Sequential test baseline (respect `.agents/local-env.md`, `-Xmx2g`, no parallel suites):**
  - `.\mvnw.cmd -B -o -pl backend test`
  - `npm --prefix frontend run test`

## 5. Report Structure

Deliver a concise report with:
1. **Security findings** grouped by severity (`Critical`, `High`, `Moderate`, `Low`) + dev vs runtime impact.
2. **Outdated core dependencies** & override/exclusion hygiene notes.
3. **Config / CI / Doc drift findings** with exact file paths.
4. **Top 3–5 prioritized remediation tasks** (effort: Low/Medium/High, noting any item requiring Human Approval).
