---
name: dependency-triage
description: Triage, classify risk (SemVer/CVE), and verify automated dependency PRs (Dependabot, Renovate) without auto-merging. Load on demand for bot PR reviews.
---

# Dependency & Bot PR Triage (`dependency-triage`)

Workflow for assessing automated dependency pull requests (Dependabot / Renovate) across Maven (`backend/pom.xml`, root `pom.xml`) and npm (`frontend/package.json`).

> **Hard Gate:** Adding, removing, or merging dependency updates requires explicit Human Approval (`AGENTS.md` §5). This skill investigates, verifies, and recommends — it does **not** auto-merge or push.

## 1. List Open Dependency PRs

```powershell
gh pr list --state open --json number,title,author,headRefName,statusCheckRollup,url
```

(Or use configured read-only GitHub MCP tools if available.)

## 2. Classify Risk Tier (SemVer & Scope)

| Tier | Scope | Criteria | Minimum Verification |
|---|---|---|---|
| **Tier 1 (Low)** | Patch / lockfile only | Transitive fix or patch bump (`x.y.Z`); CI green | Typecheck / `test-compile` + narrow check |
| **Tier 2 (Medium)** | Minor bump | Direct dep in `pom.xml` or `package.json`; new features, no documented breaking changes | Full module tests + production build |
| **Tier 3 (High)** | Major bump / Coupled override / Breaking CVE | Major SemVer (`X.y.z`), Spring Boot / React / Vite / Fluent UI major bump, or failing CI | **Hold.** Summarize changelog breaking changes for human review |

## 3. Pre-Test Heuristics

1. **Unused / dead dependency check:** Search `backend/src/`, `frontend/src/`, and config files (`git grep "<package>"`). Recommend closing + removing instead of upgrading dead packages.
2. **Coupled packages & overrides trap:** Check `frontend/package.json` (`overrides`, if any) and Maven `<dependencyManagement>` / parent BOM (`spring-boot-starter-parent`). Run `npm --prefix frontend ls <pkg>` to confirm major-version compatibility before recommending a bump.
3. **Active CVE correlation:** Run `npm --prefix frontend audit --audit-level=high` (recall CI marks `npm audit` `continue-on-error: true`). Flag PRs that remediate active High/Critical CVEs.
4. **Tooling coupling:** If a dev dependency maps directly to an npm script or Maven plugin (e.g., `openapi-typescript`, `spotbugs-maven-plugin`, `eslint`), execute that specific script/plugin during verification.

## 4. Verification Commands (Sequential, `-Xmx2g`, Offline Where Possible)

> Check `.agents/local-env.md` first. Do **not** run backend and frontend full suites in parallel. Do **not** start Docker/Testcontainers without asking.

- **Frontend:**
  ```powershell
  npm --prefix frontend ci
  npm --prefix frontend run typecheck
  npm --prefix frontend run lint
  npm --prefix frontend run test
  npm --prefix frontend run build
  # If openapi-typescript changed:
  npm --prefix frontend run generate:openapi
  ```
- **Backend:**
  ```powershell
  .\mvnw.cmd -B -o -pl backend test-compile
  .\mvnw.cmd -B -o -pl backend test
  # Explicit static analysis (not run by ci.yml; first run needs online to cache plugin, add -o afterwards):
  .\mvnw.cmd -B -pl backend test-compile spotbugs:check
  ```

> Unit tests in Vitest use JSDOM/mocks and do not prove real browser behavior for Tier 3 major upgrades. Never recommend auto-merging a Tier 3 bump solely on green unit tests.

## 5. Report Format

Summarize every candidate PR in a compact table:

| PR | Package | Bump | Tier | CVE Fix? | Local Verification | Recommendation |
|---|---|---|---|---|---|---|

Use clear recommendations: `Approve & Merge (needs human sign-off)`, `Hold — Breaking Changes / Human Review`, or `Blocked — Failing CI / Conflict`.
