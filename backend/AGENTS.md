# Backend Coding Playbook (`backend/AGENTS.md`)

> **Tier 2 Scoped Executable Guide** — Active when working under `backend/`.
> Truth sources: `backend/pom.xml` (versions/deps), `.github/workflows/` (CI gates), `docs/architecture/openapi/` (contracts).

## 1. Standard Package Layout (Follow Strictly — Do Not Invent New Roots)
Under `project.base_package` (from `project-profile.yaml`), organize by **vertical business feature** with strict internal layers:
```text
<base_package>/
├── common/             # Pure technical infra ONLY (zero domain rules)
│   ├── api/            # GlobalExceptionHandler (RFC 7807), ProblemDetailFactory, ErrorCode, CommonErrorCode
│   ├── security/       # SecurityConfig, CurrentUserProvider, JwtAuthenticationFilter, PublicEndpoints
│   ├── observability/  # MaskingUtils, TraceCorrelationFilter
│   └── config/         # ClockConfig (UTC), JacksonConfig
├── <small-module>/     # Flat 1-package module (e.g., audit/, limit/): public contracts + package-private internals
└── <feature>/          # Larger vertical domain (e.g., auth/, fxdeal/):
    ├── api/            # @RestController, Request/Login DTO records (@Valid)
    ├── application/    # @Service (@Transactional boundaries, AuthZ checks), immutable Response DTO records
    ├── domain/         # Entities, Value Objects, Domain Exceptions, module ErrorCode enum, Domain Rules
    └── infrastructure/ # Spring Data JPA Repositories (package-private where possible), External Adapters, module SecurityConfig
```
- **Layering & Extraction Law:** `api` -> `application` -> `domain` / `infrastructure`. Keep `common/` free of business rules (each module owns its `ErrorCode` enum and `PublicEndpoints` bean).
- **Visibility & DB Ownership:** Prefer `package-private` for internal entities/repositories/adapters; never import another module's repository or create cross-module SQL `FOREIGN KEY` constraints/JOINs.
- `api` controllers MUST NOT inject repositories or return JPA `@Entity` objects.
- `domain` MUST NOT depend on `api` DTOs or Spring Web classes.

## 2. Concrete Java 17 & Spring Boot 3.x Patterns
- **DTOs & Validation:** Use immutable Java `record` types in `api/` with Jakarta Bean Validation (`@NotNull`, `@NotBlank`, `@Positive`, `@Size`, `@Digits`). Validate every external request at the controller boundary (`@Valid`).
- **Dependency Injection:** Constructor injection only (`private final` fields + constructor or Lombok `@RequiredArgsConstructor` if in `pom.xml`). **Never** use field `@Autowired`.
- **Money & Time:**
  - Money/rates/quantities: `BigDecimal` ONLY with explicit scale and `RoundingMode` (never `double`/`float`, never `new BigDecimal(double)`).
  - Time: Inject `java.time.Clock` (UTC) and persist `Instant` / `OffsetDateTime` in UTC. Never call `LocalDateTime.now()` for persisted business timestamps.
- **Transactions & Concurrency:**
  - Place `@Transactional` on `application/` service methods only (`@Transactional(readOnly = true)` for reads).
  - **Never** hold open DB transactions across remote HTTP, Kafka/RabbitMQ, or file I/O calls.
  - Guard contended aggregates with `@Version` (optimistic lock) or bounded `SELECT ... FOR UPDATE` (pessimistic lock) for balance/ledger updates.
- **Error Handling (RFC 7807):**
  - Throw typed domain exceptions (`ResourceNotFoundException`, `BusinessRuleViolationException`, `ConflictException`).
  - Map centrally in `GlobalExceptionHandler` (`@RestControllerAdvice`) to `ProblemDetail` (`application/problem+json`) matching `docs/standards/api-and-db-standards.md`. Never leak stack traces or SQL messages.
- **Outbound HTTP Clients:** Use `RestClient` / `WebClient` with explicit connect + read timeouts in `RestClientConfig`, propagating W3C `traceparent`.
- **Flyway Migrations:** Place scripts in `backend/src/main/resources/db/migration/V{n}__{snake_case_desc}.sql` (match existing numbering). **Never** edit an already-applied migration; follow expand-and-contract.

## 3. Security & Telemetry Tripwires
- **AuthZ & Anti-IDOR:** Enforce both `@PreAuthorize` role gates AND object-level tenant/owner verification in `application/` service (see `docs/security/security-baseline.md`).
- **Idempotency:** Mutating retryable `POST` endpoints enforce `Idempotency-Key` per `docs/standards/api-and-db-standards.md`.
- **Logging & Metrics:** Emit structured JSON logs with W3C `traceId` (zero secrets/unmasked PII). Use bounded enum tags ONLY in Micrometer — **never** `userId`, `accountId`, `txId`, or `traceId` (see `docs/standards/observability-standards.md`).

## 4. Do / Don't Quick Reference (Common AI Mistakes)
| Avoid (Don't) | Do Instead |
|---|---|
| Returning JPA `@Entity` from `@RestController` | Map to dedicated `record` Response DTO in `api/` |
| `repository.findById(id)` without owner/tenant check | Scope query by tenant/owner or verify ownership in service (anti-IDOR) |
| Calling `restClient.post()` inside `@Transactional` | Prepare state -> commit -> call remote (or outbox) -> update status |
| `catch (Exception e) { return null; }` | Let typed domain exception bubble to `@RestControllerAdvice` -> RFC 7807 |
| `new BigDecimal(0.1)` or `double amount` | `new BigDecimal("0.10")` / `BigDecimal.valueOf(...)` + explicit `RoundingMode` |
| Modifying an applied `V1__init.sql` file | Add a new versioned `V2__<desc>.sql` Flyway migration |

## 5. Testing & Narrow Verification Commands
- **Unit (`*Test.java`):** JUnit 5 + Mockito + AssertJ (no Spring context, fast) covering domain rules, `BigDecimal` rounding, and edge cases.
- **Web Slice (`*ControllerTest.java`):** `@WebMvcTest` verifying `@Valid`, RFC 7807 JSON shape, `401/403` AuthZ, and status codes.
- **Persistence (`*RepositoryTest.java`):** `@DataJpaTest` (ask before starting Docker/Testcontainers per `.agents/local-env.md`).
- **Synthetic Data Only:** Zero real PII, tokens, or production dumps in fixtures.
- **Commands:**
  - Single test class: `./mvnw -f backend/pom.xml test -Dtest=<TestClassName>`
  - Single test method: `./mvnw -f backend/pom.xml test -Dtest=<TestClassName>#<methodName>`
  - Compile check: `./mvnw -f backend/pom.xml test-compile`
