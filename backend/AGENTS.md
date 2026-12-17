# Backend Coding Playbook (`backend/AGENTS.md`)

> **Tier 2 Scoped Executable Guide** — Active when working under `backend/`. Keep ≤ 55 lines.
> Truth sources: `backend/pom.xml`, `.github/workflows/`, `docs/architecture/openapi/`, `docs/architecture/module-dependency-matrix.md`, and nearby source/tests.

## 1. On-Demand Pattern References
Load ONLY the relevant reference from `.agents/skills/backend-patterns/references/`:
- `layering.md` — vertical package layout, strict acyclic 4-layer DAG, Correct vs. Wrong organization
- `jpa-flyway.md` — DTO records, `BigDecimal`/UTC `Clock`, `@Transactional`, `@Version`, JPQL `@Param` enums, Flyway
- `security-telemetry.md` — AuthZ/Anti-IDOR, RFC 7807 `DomainErrorCategory`, `MaskingUtils` PII redaction, idempotency, metrics
- `testing.md` — JUnit 5, `@WebMvcTest`, `@DataJpaTest`, cross-module isolation, Do/Don't table

## 2. Hard Architecture & Layering Constraints
- Organize under `project.base_package` (`project-profile.yaml`) into `common/` (pure technical infra, zero domain rules) and vertical business modules: flat 1-package (`≤ ~8` classes) or 4-layer (`api/`, `application/`, `domain/`, `infrastructure/`).
- **Strict Acyclic DAG (`ArchitectureBoundaryTest` enforced):**
  - `api` -> `application`, `domain`, `common` (**NEVER** `infrastructure`/repositories).
  - `application` -> `domain`, `infrastructure` (adapters/repos only; use `domain` ports for `@ConfigurationProperties`), `common`, and public contracts of shared flat modules.
  - `infrastructure` -> `domain`, `common` (**NEVER** `api` or `application`).
  - `domain` -> `common.api` (HTTP-free), JDK/JPA only (**NEVER** `org.springframework.http.*`/`web.*` or outer layers).
- **DB & Module Isolation (`ADR-0001`):** Never import another module's repository or add cross-module SQL `FOREIGN KEY`/JOINs. Do not add top-level modules, Maven dependencies, or relax `ArchitectureBoundaryTest` without Human Approval (`AGENTS.md` §5).

## 3. Core Implementation Guardrails
- **DI & DTOs:** Constructor injection only (`private final`; never field `@Autowired`). Request DTOs (`@Valid`) in `api/`; immutable Response `record` DTOs in `application/` (never return JPA `@Entity`).
- **Money & Time:** `BigDecimal` only with explicit scale & `RoundingMode` (never `double`/`float`); UTC `Clock` + `Instant`/`OffsetDateTime` (never `LocalDateTime.now()`).
- **Transactions, JPQL & Flyway:** `@Transactional` on `application/` services only (never hold DB tx across remote I/O). Call `saveAndFlush(...)` before mapping mutated `@Version` entities. Bind enums via `@Param` in `@Query` (`RepositoryJpqlContractTest` enforced). Prevent N+1 queries (`FetchType.LAZY`, `@EntityGraph`/`JOIN FETCH`, two-step `Pageable`, no loop queries — `docs/standards/api-and-db-standards.md` §4). Never edit applied Flyway migrations; use expand-and-contract.
- **Errors, Security & Telemetry:** Throw HTTP-free `DomainErrorCategory` exceptions mapped centrally to RFC 7807 `ProblemDetail`. Enforce `@PreAuthorize` + object-level Anti-IDOR in `application/`. Sanitize all audit payloads via `MaskingUtils`; never log secrets/PII; use bounded enum tags only in Micrometer.

## 4. Narrow Verification Commands (Windows PowerShell, Offline)
Respect `.agents/local-env.md` (`-Xmx2g`, no parallel full suites, ask before Docker/Testcontainers). Prefer `backend/pom.xml` if commands change:
- Compile check: `.\mvnw.cmd -B -o -pl backend test-compile`
- Single test class: `.\mvnw.cmd -B -o -pl backend test "-Dtest=ArchitectureBoundaryTest"`
- Single test method: `.\mvnw.cmd -B -o -pl backend test "-Dtest=MaskingUtilsTest#masksFullNameAndConfidentialKeys"`
- Full backend suite: `.\mvnw.cmd -B -o -pl backend test`
