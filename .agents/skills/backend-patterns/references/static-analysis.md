# Backend Static Analysis & Quality Gate Guide

Use this checklist locally when writing or reviewing `backend/` code or preparing for Staging/Production hardening. Always verify plugin versions and settings in `backend/pom.xml` and `.github/workflows/`.

## 1. Current CI Status (`[CURRENT]`)

- **SpotBugs (`com.github.spotbugs:spotbugs-maven-plugin:4.8.6.0`):** Configured in `backend/pom.xml` with `effort=Max`, `threshold=Low`, `includeFilterFile=spotbugs-include.xml`, `excludeFilterFile=spotbugs-exclude.xml`, and **`failOnError=false`**.
- **CI Execution Gap:** `.github/workflows/ci.yml` and `.github/workflows/backend-ci-cd.yml` currently run `mvn -B -T 1C -f backend/pom.xml test`, which does **not** invoke SpotBugs. Never claim a green CI test run means SpotBugs passed.
- **Explicit Local Run (`-Xmx2g`; first run needs online to cache plugin, add `-o` afterwards):**
  ```powershell
  .\mvnw.cmd -B -pl backend test-compile spotbugs:check
  ```
  (On Unix: `./mvnw -B -pl backend test-compile spotbugs:check`.)

## 2. Common Findings & Safe Fixes

- **`EI_EXPOSE_REP` / `EI_EXPOSE_REP2`:** Prefer immutable Java `record` DTOs or defensive copies (`List.copyOf(...)`, `Map.copyOf(...)`) instead of returning or storing raw mutable collections/arrays.
- **`NP_NULL_ON_SOME_PATH` / `Optional` misuse:** Guard nullable inputs at boundaries; avoid unguarded `.get()` on `Optional` — use `orElseThrow(...)`, `map(...)`, or `ifPresent(...)`.
- **`OBL_UNSATISFIED_OBLIGATION` / resource leaks:** Wrap streams, readers, and connections in `try-with-resources`.
- **`SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE`:** Never concatenate input into SQL/JPQL; use bound `@Param` parameters (also guarded by `RepositoryJpqlContractTest`).
- **`REC_CATCH_EXCEPTION` / swallowed errors:** Catch specific exceptions and preserve cause/context; map domain failures to `DomainErrorCategory` (RFC 7807 `ProblemDetail`).
- **Dead code / commented-out code:** Delete unused imports, locals, and commented blocks instead of leaving them behind.

## 3. Non-Negotiable Remediation Rules

- **Do not silence gates:** Never widen `spotbugs-exclude.xml`, add broad `@SuppressFBWarnings`, or lower thresholds just to make a check green without explicit Human Approval (`AGENTS.md` §5).
- **Keep existing filter scope tight:** `spotbugs-exclude.xml` currently excludes generated code (`com.enterprise.tfx.api.generated`), tests, and DTO mutability findings (`EI_EXPOSE_REP*`, `MS_MUTABLE_ARRAY`). Verify any new exclusion is a proven false positive.
- **Preserve test strength:** Fix underlying defects without weakening assertions or removing regression coverage.
