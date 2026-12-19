# API & Database Engineering Standards

## 1. OpenAPI 3.1 Contract-First Conventions
- **Contract-First:** Define and review OpenAPI 3.1 YAML under `docs/architecture/openapi/` before coding endpoints or regenerating frontend clients.
- **Naming & Formats:** URI prefix `/api/v1/<plural-kebab-resource>` (e.g., `/api/v1/fx-deals`). Use `camelCase` JSON fields, ISO-8601 UTC timestamps (`2026-12-14T08:30:00Z`), and JSON **strings** (e.g., `"12500.50"`) for high-precision monetary amounts and rates to avoid IEEE-754 float precision loss.
- **`BigDecimal` End-to-End Standard (DB ↔ Service ↔ DTO ↔ JSON):**
  - Java Request/Response DTOs MUST use `BigDecimal` (never `String`, `Double`, or `Float`).
  - Serialize/deserialize as plain JSON strings using `@JsonFormat(shape = JsonFormat.Shape.STRING)` and `spring.jackson.generator.write-bigdecimal-as-plain: true` (plus `JsonGenerator.Feature.WRITE_BIGDECIMAL_AS_PLAIN` on any custom `ObjectMapper` such as `RequestPayloadHasher`) to prevent scientific notation (`"1E-7"`).
  - Match Bean Validation exactly to DB `NUMERIC(P, S)` (`integer = P - S`, `fraction = S`): `@NotNull` (if DB `NOT NULL`), `@DecimalMin(value = "0.0", inclusive = false)` (for strictly positive amounts/rates), `@Digits(integer = 15, fraction = 4)` for `NUMERIC(19,4)`, and `@Digits(integer = 13, fraction = 6)` for `NUMERIC(19,6)`.
  - API schema definitions live in OpenAPI 3.1 `docs/architecture/openapi/tfx-v1.yaml` (`type: string`, bounded `pattern`, Contract-First — no `springdoc` runtime dependency).
  - Never pass `MathContext` to `BigDecimal.multiply(...)` before final `setScale(..., RoundingMode)` (avoids double rounding); never round thresholds UP (`RoundingMode.CEILING`).
- **Canonical Pagination Envelope (Collection Responses):**
```json
{
  "items": [],
  "page": 0,
  "size": 20,
  "totalElements": 142,
  "totalPages": 8
}
```
  Enforce bounded server-side page sizes: default `size=20`, hard maximum `size=100`.
- **Idempotency (`Idempotency-Key` Header):**
  - Required on retryable mutating `POST`/command endpoints (payments, orders, state-creating actions).
  - Persist `(idempotency_key, endpoint, actor_id, request_sha256, status_code, response_body, created_at)` with a unique constraint on `(idempotency_key, endpoint, actor_id)`.
  - Same key + identical request hash -> replay stored response deterministically. Same key + different hash -> return `409 Conflict` (RFC 7807).

## 2. Canonical RFC 7807 Error Contract (`application/problem+json`)
Every `4xx`/`5xx` API response MUST match this exact JSON schema (never raw framework defaults, SQL fragments, or stack traces):
```json
{
  "type": "https://errors.enterprise.internal/validation-failed",
  "title": "Validation Failed",
  "status": 400,
  "detail": "One or more fields failed validation.",
  "instance": "/api/v1/transfers",
  "errorCode": "VALIDATION_ERROR",
  "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
  "errors": [
    { "field": "amount", "message": "must be greater than 0" }
  ]
}
```

## 3. PostgreSQL & Flyway Concrete Standards
- **Ownership:** One service owns writes to a given table/schema; cross-service integration happens via APIs or events, never shared mutable tables.
- **Standard Column Types:**
  - Primary Keys: `UUID` (or `BIGINT GENERATED ALWAYS AS IDENTITY` if monotonic order required — stay consistent per service).
  - Money / Rates: `NUMERIC(19, 4)` (or domain-required precision, e.g., `NUMERIC(19, 6)` for FX rates). Never `REAL` or `DOUBLE PRECISION`.
  - Timestamps: `TIMESTAMPTZ NOT NULL DEFAULT NOW()` (UTC always).
  - Optimistic Locking: `version BIGINT NOT NULL DEFAULT 0` mapped to JPA `@Version`.
- **Naming & Indexes:** `snake_case` plural table names; index all foreign keys and frequent query filters (`CREATE INDEX CONCURRENTLY` in non-transactional migration for large production tables when required).
- **Expand-and-Contract Migrations:** Never edit an already-applied Flyway migration and never drop/rename a live column in a single release. Phase 1: add new nullable/default column + dual-write/backfill -> Phase 2: switch reads -> Phase 3: drop old column in a later deploy.
- **Concurrency:** Use `@Version` for contended aggregates or bounded `SELECT ... FOR UPDATE` with lock timeout for ledger/balance mutations.

## 4. N+1 Query Prevention & JPA Fetch Standards
- **Lazy by Default & No OSIV:** All JPA associations (`@ManyToOne`, `@OneToOne`, `@OneToMany`, `@ManyToMany`) MUST use `FetchType.LAZY` (explicitly override JPA's default `EAGER` on `@ManyToOne`/`@OneToOne`). Keep `spring.jpa.open-in-view: false` so accidental lazy-loading outside `@Transactional` fails fast.
- **Explicit Fetch for Object Graphs:** When an endpoint or service requires child/associated entities, load them explicitly in the query via `@EntityGraph` or `JOIN FETCH` on dedicated repository methods. Watch Cartesian product size when fetching multiple `@ManyToMany` / `@OneToMany` `Set`s simultaneously; prefer `hibernate.default_batch_fetch_size` or split queries if fan-out grows.
- **Never Combine `JOIN FETCH` / Collection `@EntityGraph` with `Pageable`:** Do NOT paginate queries that fetch-join `@OneToMany` or `@ManyToMany` collections (triggers Hibernate `HHH90003004` in-memory pagination and breaks SQL `LIMIT`/`OFFSET`). Use the **two-step pagination pattern** (see `UserSearchRepository`):
  1. Query the paginated list of IDs (`LIMIT`/`OFFSET`) + total `COUNT`.
  2. Hydrate the full entity graph for those IDs via `WHERE id IN (:ids)` with `@EntityGraph` / `JOIN FETCH`, preserving the Step 1 order in memory.
- **DTO Projections for Read-Only Lists:** Prefer JPQL constructor expressions (`SELECT new ...`) or Spring Data interface projections for read-only blotters, summaries, and reports instead of hydrating full JPA entity graphs.
- **No Queries or Lazy Access Inside Loops & Query-Count Verification:** Never call `repository.findById(...)` / `findBy...` or trigger uninitialized lazy associations inside `for` loops or `.stream().map(...)` (batch-load via `findAllByIdIn(...)` into a `Map` beforehand). For complex query paths, verify bounded `O(1)` SQL query counts in `@DataJpaTest` / integration tests (e.g., via Hibernate `Statistics.getPrepareStatementCount()` or a datasource proxy).
