# Session Handoff (`docs/SESSION_HANDOFF.md`)

> Active state only (<= 40 lines). Archive completed wave notes to `docs/architecture/INDEX.md` or git history.

- **Project:** TFX (`com.enterprise.tfx`) | **Updated:** 2026-12-23
- **Git:** `feat/audit-remediation` @ `3c1197c` (synced w/ `origin/feat/audit-remediation`; `main` not fetched in this clone).
- **DB:** Latest migration `V13` (`0` migrations added in `b6527c0..3c1197c`); live Neon migrated through `V13` (`2026-12-19`).

## Recent Committed Milestones (`b6527c0..3c1197c`)
- `3c1197c`: Exposed `GET /actuator/prometheus` in `SecurityConfig.PLATFORM_PUBLIC_ENDPOINTS`.
- `d02432f`: Auth session cap (`2h` idle / `8h` absolute via `family_id`) & fail-closed CORS origins (`5ced6cc` normalized `allowedOrigins` + refresh WARN log).
- `8bb7bbc` / `40fdeaa` / `3a4aea2`: CI/CD workflow tuning (`.github/workflows/*`), `Dockerfile`, and `backend/.dockerignore`.
- `a0812ee` / `3481b2a` / `b6527c0`: Roles 2D matrix UI; Pending Approvals Bell; `@Fallback` outbox publisher fix.

## Uncommitted Working Tree
- 12-file `.md` AI-context refactor (~48% baseline `.md` token cut; `AGENTS.md`, `{backend,frontend}/AGENTS.md`, `docs/SESSION_HANDOFF.md`, `docs/operations/{INDEX,local-manual-test-guide}.md`, `.agents/{roles/dev,rules/frontend,skills/frontend-patterns/references/styling-fluent}.md`, `.github/{copilot-instructions,instructions/*}.md`).
- Note: `frontend/target/antrun/build-main.xml` remains tracked in git index despite `.gitignore` (optionally `git rm --cached`).

## Verification Status (Honest Carry-Over)
- **This session (`2026-12-23`):** `.md` token/diff/link audit only (113 paths checked, 0 broken new links); no BE/FE build or tests executed.
- **Prior recorded checks (pre-`d02432f` / `3c1197c`):** BE targeted `@Fallback` 19/19 & Bell 16/16; BE full 151 run, 0 fail, 1 skipped (`LimitSchemaPostgresIntegrationTest`, no Docker); FE `generate:openapi`/`typecheck`/`lint`/`build` exit 0 & full suite 16 files / 45 tests pass.

## Not Verified / Open Risks
- **Security (`3c1197c`):** `/actuator/prometheus` is now public (`SecurityConfig.java:39`); restrict before staging/prod.
- **Unverified commits:** `d02432f`, `3c1197c`, and CI workflow changes (`40fdeaa`) need fresh BE/FE test & live boot (`.\run-test.cmd`, `TC-16..TC-23`, `OD-14`) confirmation.
- `LimitSchemaPostgresIntegrationTest` + native SQL (`FOR UPDATE SKIP LOCKED`, `deleteExpiredRecordsBatch`) unverified on live PG16 (no Docker).
- `scripts/run-active-test.ps1:44`: `Start-Process` may drop `ExitCode` without caching `$be.Handle`.
- Remote outbox broker needs Flyway `V14+` two-phase lease (`lease_until_utc`/`PROCESSING`).
- CI: `spotbugs:4.8.6.0` `failOnError:false`, `npm audit` `continue-on-error:true`. Pre-Staging: KMS RSA (`RSK-02`), RBAC Model 2 (`ADR-0007`), `OD-08`, `OD-09` (OIDC).

## Next (`[TARGET]`)
1. Commit the 12-file `.md` refactor on `feat/audit-remediation` (optional: `git rm --cached frontend/target/antrun/build-main.xml`).
2. Re-run BE/FE tests & verify `/actuator/prometheus` access policy for `d02432f`/`3c1197c` + live `TC-16..TC-23`.
3. Wave 3B: `/plan` Contract-First BRD/ADR/OpenAPI for Settlement/SSI/ISO 20022 (+ `V14` outbox lease if remote broker added).
