# Next AI Session Entry Point — Dynamic RBAC (`ADR-0007`)

1. **Project Identification:**
   - **Name / Code:** Treasury FX Engine (`TFX`) — Base package `com.enterprise.tfx`
   - **Workspace:** `d:\enterprise-ai-starter-kit` (Java 17 / Spring Boot 3.4.5 / PostgreSQL 16 + React 18 / TypeScript 5 / Tailwind CSS v4 Monorepo, Modular Monolith)
   - **Branch / Base Commit:** `feat/new-feature` @ `02e7028` (plus uncommitted documentation-only ADR-0007 deliverables)

2. **Current Task Status:**
   - **Completed (Documentation Only):** Dynamic RBAC architectural & security decisions finalized as `Proposed` in `ADR-0007`, Standardized Permission Catalog (27 permissions + `SOD-01..07`), RBAC Security Governance (Role Lifecycle + Model 1 MVP + Model 2 Production upgrade spec), and `AGENTS.md` / SSOT indexes updated.
   - **Not Started (`BLOCKED` at Human Approval Gate):** Zero code, DB/Flyway, OpenAPI (`tfx-v1.yaml`), or Frontend changes have been made.

3. **Detailed Handoff Document:**
   - Read in full first: [`docs/ai-context/HANDOFF_RBAC_DYNAMIC_CONFIGURATION.md`](./HANDOFF_RBAC_DYNAMIC_CONFIGURATION.md)

4. **First Files the Next Agent Must Inspect (In Order):**
   1. `AGENTS.md` (Tier 1 Constitution & Mandatory Human Approval Gates)
   2. `.agents/local-env.md` (local RAM `-Xmx2g`, sequential Maven builds, no Docker auto-start)
   3. `docs/ai-context/HANDOFF_RBAC_DYNAMIC_CONFIGURATION.md`
   4. `docs/architecture/adr/ADR-0007-dynamic-rbac-permission-governance.md`
   5. `docs/security/rbac-permission-catalog.md`
   6. `docs/security/rbac-security-governance.md`
   7. `docs/architecture/open-decisions.md` (`OD-13`)

5. **Exact Next Task:**
   - Check `git status --short`.
   - Obtain explicit human decisions on **`DEC-RBAC-01` through `DEC-RBAC-05`** (defined in `ADR-0007` §8 and `HANDOFF_RBAC_DYNAMIC_CONFIGURATION.md` §E.2).
   - Once approved: promote `ADR-0007` to `Approved`, update `OD-13`, and produce the **Target Architecture LLD & Implementation Plan** (Flyway DDL/seed, `tfx-v1.yaml` contract additions, `com.enterprise.tfx.auth` implementation within `ArchitectureBoundaryTest` DAG, and `frontend/src/features/roles/`).

6. **Mandatory Approval Restrictions (`AGENTS.md` §5 — DO NOT BYPASS):**
   - **DO NOT** modify Java/TypeScript code, create/run Flyway migrations, alter `V1`/`V2`, edit `docs/architecture/openapi/tfx-v1.yaml`, alter approved `ADR-0001..0006`, add Maven/npm dependencies, relax SoD/`SYSTEM_ADMIN`/`AUDITOR` protections, switch between Model 1 and Model 2, or run `git commit`/`push`/`merge` until explicit human approval is granted.
