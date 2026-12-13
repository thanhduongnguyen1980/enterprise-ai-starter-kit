# API & Database Engineering Standards

## 1. OpenAPI 3.1 Contract-First Conventions
- **Contract-First:** Define and review OpenAPI 3.1 YAML under `docs/architecture/openapi/` before coding endpoints or regenerating frontend clients.
- **Naming & Formats:** URI prefix `/api/v1/<plural-kebab-resource>` (e.g., `/api/v1/fx-deals`). Use `camelCase` JSON fields, ISO-8601 UTC timestamps (`2026-12-14T08:30:00Z`), and JSON **strings** (e.g., `"12500.50"`) for high-precision monetary amounts to avoid IEEE-754 float precision loss.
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
