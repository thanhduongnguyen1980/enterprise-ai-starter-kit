# Backend Coding Playbook (`backend/AGENTS.md`)

> **Tier 2 Scoped Executable Guide** — Active when working under `backend/`.
> Truth sources: `backend/pom.xml` (versions/deps), `.github/workflows/` (CI gates), `docs/architecture/openapi/` (contracts), `docs/refactoring/TARGET_ARCHITECTURE.md`, and `docs/refactoring/MODULE_DEPENDENCY_MATRIX.md`.

## 1. Standard Package Layout (Follow Strictly — Do Not Invent New Roots)
Under `project.base_package` (`com.enterprise.tfx`), organize by **vertical business module** with strict internal boundaries:
```text
com.enterprise.tfx/
├── common/             # Pure technical infrastructure ONLY (zero domain rules or business-module imports)
│   ├── api/            # GlobalExceptionHandler (RFC 7807), ProblemDetailFactory, DomainErrorCategory, ErrorCode, CommonErrorCode, PageResponse
│   ├── security/       # SecurityConfig, SecurityProblemWriter, CurrentUserProvider, JwtAuthenticationFilter, JwtTokenVerifier, SessionStatusChecker, PublicEndpoints
│   ├── observability/  # MaskingUtils (PII + secret redaction), TraceCorrelationFilter (W3C traceparent)
│   └── config/         # ClockConfig (UTC), JacksonConfig
├── <small-module>/     # Flat 1-package module (e.g., audit/, limit/) when <= ~8 classes: public contracts + package-private internals
└── <feature>/          # Larger vertical domain (e.g., auth/, referencedata/, fxdeal/):
    ├── api/            # @RestController, @Valid Request DTO records, HTTP-edge helpers (e.g., cookie/request sanitizers)
    ├── application/    # @Service (@Transactional boundaries, AuthZ checks), focused query/command/guard helpers, immutable Response DTO records
    ├── domain/         # Entities, Value Objects, Domain Ports (e.g., JwtTokenProvider, AuthSettings), Domain Exceptions (DomainErrorCategory), ErrorCode enum, Domain Rules
    └── infrastructure/ # Spring Data JPA Repositories, External/Security Adapters, @ConfigurationProperties implementing domain ports
```
- **Strict Acyclic Layering (`ArchitectureBoundaryTest` enforced):**
  - `api` -> `application`, `domain`, `common` (**NEVER** `infrastructure` or repositories).
  - `application` -> `domain`, `infrastructure` (repositories/adapters only, **NEVER** concrete `@ConfigurationProperties` — use a `domain` port like `AuthSettings`), `common`, and public contracts of `audit`/`limit`.
  - `infrastructure` -> `domain`, `common` (**NEVER** `api` or `application` — place ports in `domain/` or `common/` to prevent cycles!).
  - `domain` -> `common.api` (HTTP-free `DomainErrorCategory`, `ErrorCode`, `DomainException`), JDK/JPA only (**NEVER** `org.springframework.http.*`, `org.springframework.web.*`, or outer layers).
- **Flat vs 4-Layer Rule:** Use a flat single package (`audit/`, `limit/`) for small cohesive modules (≤ ~8 classes) with package-private internals; adopt 4 sub-packages (`api/`, `application/`, `domain/`, `infrastructure/`) when a module has multi-endpoint controllers, domain rules, and multiple repositories.
- **Visibility, Ownership & DB Boundary:** Prefer `package-private` for internal adapters/helpers; **never** import another module's repository or create cross-module SQL `FOREIGN KEY` constraints/JOINs (`ADR-0001`). Do not move module-owned concepts (e.g., `desks`, `RoleAuthorityRegistry`) into `common/` without an approved ADR.
- **No Unilateral Architecture Changes:** AI agents MUST NOT create new top-level modules, add Maven dependencies, or relax `ArchitectureBoundaryTest` without explicit human approval.

## 2. Concrete Java 17 & Spring Boot 3.x Patterns
- **DTO Placement & Validation:**
  - Put `@Valid` Request DTO records (and HTTP-only wrappers like `LoginResponse`) in `api/`.
  - Put service-returned immutable Response DTO records in `application/` (never return JPA `@Entity` objects from controllers).
- **Dependency Injection:** Constructor injection only (`private final` fields). **Never** use field `@Autowired`.
- **Money & Time:**
  - Money/rates/quantities: `BigDecimal` ONLY with explicit scale and `RoundingMode` (never `double`/`float`, never `new BigDecimal(double)`).
  - Time: Inject `java.time.Clock` (UTC) and persist `Instant` / `OffsetDateTime` in UTC. Never call `LocalDateTime.now()` for persisted business timestamps.
- **Transactions, JPQL & Concurrency:**
  - Place `@Transactional` on `application/` service methods only (`@Transactional(readOnly = true)` for reads).
  - **Never** hold open DB transactions across remote HTTP, Kafka/RabbitMQ, or file I/O calls.
  - Guard contended aggregates with `@Version` (optimistic lock) or bounded `SELECT ... FOR UPDATE` (pessimistic lock). When returning an updated DTO containing `@Version` after mutating an entity inside `@Transactional`, call `saveAndFlush(...)` so Hibernate increments `@Version` before DTO serialization.
  - **JPQL Enum Binding (`RepositoryJpqlContractTest` enforced):** Pass enum constants via `@Param` bindings rather than hardcoding fully-qualified enum package names inside `@Query` strings.
- **Error Handling (RFC 7807):**
  - Throw typed domain exceptions in `domain/` using `DomainErrorCategory` (never `HttpStatus`).
  - Map centrally in `GlobalExceptionHandler` (`@RestControllerAdvice`) to `ProblemDetail` (`application/problem+json`) matching `docs/standards/api-and-db-standards.md`. Never leak stack traces or SQL messages.
- **Flyway Migrations:** Place scripts in `backend/src/main/resources/db/migration/V{n}__{snake_case_desc}.sql`. **Never** edit an already-applied migration; follow expand-and-contract.

## 3. Security & Telemetry Tripwires
- **AuthZ & Anti-IDOR:** Enforce both `@PreAuthorize` role gates AND object-level tenant/owner/desk verification in `application/` service (see `docs/security/security-baseline.md`).
- **PII & Audit Redaction:** Every `audit_events` payload passes through `MaskingUtils.sanitizeAuditMetadata(...)` (masks email, person-name fields such as `fullName`, confidential identifiers, and redacts secret/token keys recursively). Never log passwords, JWTs, refresh tokens, or unmasked PII.
- **Idempotency:** Mutating retryable `POST` endpoints enforce `Idempotency-Key` per `docs/standards/api-and-db-standards.md`.
- **Logging & Metrics:** Emit structured JSON logs with W3C `traceId`. Use bounded enum tags ONLY in Micrometer — **never** `userId`, `accountId`, `txId`, or `traceId` (see `docs/standards/observability-standards.md`).

## 4. Correct vs Wrong Code Organization Examples
- **Ports & Infrastructure Inversion**
  - **Correct:** Declare `JwtTokenProvider` and `AuthSettings` in `auth/domain/`; have `auth/infrastructure/JwtTokenService` and `AuthProperties` implement them.
  - **Wrong:** Declare `JwtTokenProvider` in `auth/application/` and implement it in `auth/infrastructure/` (creates an `application <-> infrastructure` cycle).
- **Domain Exceptions**
  - **Correct:** `super(DomainErrorCategory.CONFLICT, UserManagementErrorCode.USER_ALREADY_EXISTS, message)` in `auth/domain/`.
  - **Wrong:** Importing `org.springframework.http.HttpStatus` inside `auth/domain/`.
- **HTTP Helpers & Controllers**
  - **Correct:** Keep `RefreshTokenCookieHelper` and `ClientMetadataSanitizer` in `auth/api/` depending on `AuthSettings`; split large services into focused `UserQueryService` (reads), `UserManagementService` (commands), `UserAccessGuard`, and `AuthAuditLogger`.
  - **Wrong:** Placing servlet cookie helpers in `auth/infrastructure/` and importing `auth.infrastructure.*` from `auth/api/` controllers, or accumulating 800+ lines of mixed reads/writes in one God service.
- **Cross-Module Test Isolation**
  - **Correct:** In `audit` `@WebMvcTest` suites, use `common.security.StubJwtTokenVerifier` so `audit` tests never depend on `auth` internals.
  - **Wrong:** Importing `auth.infrastructure.JwtTokenService` inside `audit` tests.

## 5. Do / Don't Quick Reference
| Avoid (Don't) | Do Instead |
|---|---|
| Returning JPA `@Entity` from `@RestController` | Map to dedicated immutable `record` Response DTO in `application/` |
| Hardcoding `com.enterprise.tfx...Status.ACTIVE` in `@Query` | Bind enum via `@Param("status")` with a `default` repository convenience method |
| `repository.save(entity)` then reading `entity.getVersion()` for response | Call `repository.saveAndFlush(entity)` so optimistic `@Version` increments before mapping |
| `repository.findById(id)` without owner/tenant/desk check | Scope query or verify ownership in `application/` service (anti-IDOR) |
| Calling `restClient.post()` inside `@Transactional` | Prepare state -> commit -> call remote (or outbox) -> update status |
| `new BigDecimal(0.1)` or `double amount` | `new BigDecimal("0.10")` / `BigDecimal.valueOf(...)` + explicit `RoundingMode` |
| Modifying an applied `V1`/`V2` SQL file | Add a new versioned `V{n}__<desc>.sql` Flyway migration |

## 6. Testing & Narrow Verification Commands
- **Architecture & Contract Guards:** `ArchitectureBoundaryTest` (module/layer import DAG) and `RepositoryJpqlContractTest` (zero hardcoded JPQL enum FQCNs) run on every backend test execution.
- **Unit (`*Test.java`):** JUnit 5 + Mockito + AssertJ (no Spring context, fast).
- **Web Slice (`*ControllerTest.java`):** `@WebMvcTest` verifying `@Valid`, RFC 7807 JSON shape, `401/403` AuthZ, and status codes.
- **Persistence (`*RepositoryTest.java`):** `@DataJpaTest` (ask before starting Docker/Testcontainers per `.agents/local-env.md`).
- **Synthetic Data Only:** Zero real PII, tokens, or production dumps in fixtures.
- **Commands (Windows PowerShell, offline-capable):**
  - Full backend suite: `.\mvnw.cmd -B -o -pl backend test`
  - Single test class: `.\mvnw.cmd -B -o -pl backend test "-Dtest=ArchitectureBoundaryTest"`
  - Single test method: `.\mvnw.cmd -B -o -pl backend test "-Dtest=MaskingUtilsTest#masksFullNameAndConfidentialKeys"`
  - Compile check: `.\mvnw.cmd -B -o -pl backend test-compile`
