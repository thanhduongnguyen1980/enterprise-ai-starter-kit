# Backend Playbook (`backend/AGENTS.md`)

> Tier 2 guide for `backend/` (<= 55 lines). Truth sources: `backend/pom.xml`, `.github/workflows/`, `docs/architecture/module-dependency-matrix.md`.
> Pattern references (load ONLY what matches): `.agents/skills/backend-patterns/SKILL.md` (`layering`, `jpa-flyway`, `security-telemetry`, `testing`, `static-analysis`).

## 1. Hard Architecture Boundaries (`ArchitectureBoundaryTest`)
- Base package: `project.base_package` (`common/` pure infra + vertical modules: flat `≤ ~8` classes or 4-layer `api/`, `application/`, `domain/`, `infrastructure/`).
- Strict acyclic DAG: `api` → `application`/`domain`/`common` (never `infrastructure`); `application` → `domain`/`infrastructure`/`common` (ports in `domain/` for `@ConfigurationProperties`); `infrastructure` → `domain`/`common`; `domain` → `common.api`/JDK/JPA only (HTTP-free).
- `ADR-0001`: no cross-module repo imports, SQL `FOREIGN KEY`/JOINs, new top-level modules, or Maven deps without Human Approval (`AGENTS.md` §5).

## 2. Critical Invariants (Details in `backend-patterns/references/*`)
- Constructor injection only (`private final`); `@Valid` Request DTOs in `api/`, immutable Response `record`s in `application/` (never return `@Entity`).
- `BigDecimal` (explicit scale/`RoundingMode`) & UTC `Clock` + `Instant`/`OffsetDateTime`.
- `@Transactional` on `application/` only (never across remote I/O); `saveAndFlush(...)` before mapping mutated `@Version`; `@Param` enums in JPQL (`RepositoryJpqlContractTest`); `FetchType.LAZY` / no N+1; never edit applied Flyway migrations.
- Throw `DomainErrorCategory` (mapped to RFC 7807 `ProblemDetail`); `@PreAuthorize` + Anti-IDOR in `application/`; sanitize audits via `MaskingUtils`; bounded Micrometer tags only.

## 3. Narrow Verification Commands (Offline, `-Xmx2g`, No Parallel Full Suites, Ask Before Docker/Testcontainers)
Check `.agents/local-env.md` & `backend/pom.xml` (use `.\mvnw.cmd` on Windows, `./mvnw` on Unix):
- Compile: `./mvnw -B -o -pl backend test-compile`
- Single class: `./mvnw -B -o -pl backend test "-Dtest=ArchitectureBoundaryTest"`
- Single method: `./mvnw -B -o -pl backend test "-Dtest=MaskingUtilsTest#masksFullNameAndConfidentialKeys"`
- Full suite: `./mvnw -B -o -pl backend test`
- **Advisory CI caveat:** `spotbugs-maven-plugin` sets `failOnError=false` in `backend/pom.xml` and is **not** run by `.github/workflows/ci.yml` (`mvn ... test`). Never claim a green CI test job means SpotBugs passed; run `./mvnw -B -pl backend test-compile spotbugs:check` (first run needs online to cache the plugin; add `-o` afterwards) or see `static-analysis.md`.
