# JPA, Transactions, Precision & Flyway Patterns

## 1. DTO Placement & Dependency Injection
- Put `@Valid` Request DTO `record`s (and HTTP-edge response wrappers) in `api/`.
- Put service-returned immutable Response DTO `record`s in `application/`. Never return JPA `@Entity` objects from controllers.
- Use constructor injection only (`private final` fields). Never use field `@Autowired`.

## 2. Money & Time Precision
- **Money / Rates / Quantities:** `BigDecimal` ONLY with explicit scale and `RoundingMode` (never `double`/`float`, never `new BigDecimal(double)`). Java Request/Response DTOs use `BigDecimal` with `@JsonFormat(shape = JsonFormat.Shape.STRING)`, `spring.jackson.generator.write-bigdecimal-as-plain: true`, `@DecimalMin(inclusive = false)` (when strictly positive), and `@Digits(integer = P - S, fraction = S)` matching DB `NUMERIC(P, S)` (`docs/standards/api-and-db-standards.md` §1). Avoid `MathContext` inside `BigDecimal.multiply(...)` before final `setScale(...)`.
- **Time:** Inject `java.time.Clock` (UTC) and persist `Instant` / `OffsetDateTime` in UTC. Never call `LocalDateTime.now()` for persisted business timestamps.

## 3. Transactions, Concurrency & Hibernate 6 Entities
- Place `@Transactional` on `application/` service methods only (`@Transactional(readOnly = true)` for reads).
- **Never** hold open DB transactions across remote HTTP, messaging, or file I/O calls (prepare state -> commit -> remote call or outbox -> update status).
- Guard contended aggregates with `@Version` (optimistic lock) or bounded `SELECT ... FOR UPDATE` (pessimistic lock).
- When returning an updated DTO containing `@Version` after mutating an entity inside `@Transactional`, call `repository.saveAndFlush(entity)` so Hibernate increments `@Version` before DTO serialization.
- **Hibernate 6 Assigned-UUID Entities:**
  - If the entity has `@Version Long version`, leave `version = null` in the constructor (never `0L`) so Hibernate calls `persist()` instead of `merge()`.
  - If the entity has no `@Version`, implement `Persistable<UUID>` (`isNew() -> true` for append-only tables, or `@Transient boolean newEntity` + `@PostLoad/@PostPersist` for mutable tables).
- Do NOT place `@ConditionalOnBean(<JpaRepository>)` on `@Component` classes (component scan runs before Spring Data JPA repository registration).

## 4. JPQL & Flyway Migrations
- **JPQL Enum Binding (`RepositoryJpqlContractTest` enforced):** Pass enum constants via `@Param` bindings (with a `default` repository convenience method) rather than hardcoding fully-qualified enum package names inside `@Query` strings.
- **Flyway Scripts:** Place scripts in `backend/src/main/resources/db/migration/V{n}__{snake_case_desc}.sql`. Never edit an already-applied migration; follow expand-and-contract (`docs/standards/api-and-db-standards.md`).

## 5. N+1 Query Prevention (`docs/standards/api-and-db-standards.md` §4)
- **Lazy by Default:** Set `fetch = FetchType.LAZY` on all `@ManyToOne`, `@OneToOne`, `@OneToMany`, and `@ManyToMany` associations; keep `spring.jpa.open-in-view: false`.
- **Explicit Fetch & Two-Step Pagination:** Use `@EntityGraph` or `JOIN FETCH` when the caller needs associated entities, but **never** combine collection `JOIN FETCH`/`@EntityGraph` with `Pageable` (`HHH90003004`). Use two-step pagination (paginated ID query -> `WHERE id IN (:ids)` hydration, as in `UserSearchRepository`) or DTO projections (`SELECT new ...`) for read-only lists.
- **No Loop Queries:** Never invoke `repository.findBy*` or touch uninitialized lazy collections inside `for`/`stream` loops; batch-fetch into a `Map` first, and assert bounded `O(1)` SQL statement counts in `@DataJpaTest` for non-trivial queries.
