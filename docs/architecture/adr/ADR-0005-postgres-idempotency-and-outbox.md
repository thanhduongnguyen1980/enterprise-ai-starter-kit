# ADR-0005: PostgreSQL-Backed Idempotency Store and Transactional Outbox

- **Status:** `Approved`
- **Date:** `2026-12-14`
- **Owner:** `Software Architect`
- **State Label:** `[TARGET]`

## 1. Context & Problem Statement
Retryable mutating FX endpoints (`POST /fx-deals`, `/submit`, `/approve`, `/reject`, `/cancel`) must prevent duplicate deals/state mutations on network retries, and downstream integrations (Wave 3 Settlement/Payment Hub, Wave 4 GL) require durable domain event delivery without publish-before-commit anomalies.

## 2. Decision Drivers (NFRs & Constraints)
- **Data Integrity:** Atomic persistence of domain state, idempotency response, outbox event, and audit event.
- **Standards Compliance:** Exact `Idempotency-Key` semantics (`docs/standards/api-and-db-standards.md`): unique `(idempotency_key, endpoint, actor_id)`, SHA-256 payload check, deterministic replay, `409 Conflict` on hash mismatch.
- **Simplicity:** Avoid standing up Redis or Kafka before downstream consumers exist.

## 3. Options Considered
### Option 1: PostgreSQL Tables (`idempotency_records` + `outbox_events`) in Single ACID Transaction
- **Pros:** Strong transactional consistency with zero extra infrastructure; seamlessly attaches an Outbox Relay (Poller or Debezium -> Kafka/RabbitMQ) in Wave 3.
- **Cons / Risks:** Requires scheduled cleanup for expired `idempotency_records` (TTL 24h) once volume grows.

### Option 2: Redis Idempotency + Kafka Producer from MVP
- **Pros:** High throughput for very large scale.
- **Cons / Risks:** Dual-write inconsistency between PostgreSQL and Redis/Kafka; unnecessary infra overhead in MVP.

## 4. Decision
Adopt **Option 1** using Flyway `V4__init_idempotency_and_outbox.sql` inside PostgreSQL 16 *(Addendum `2026-12-16`: shifted from `V3` to `V4` after approving `V3__init_dynamic_rbac.sql` under `ADR-0007` / `DEC-RBAC-03`; subsequent Phase 2/3 migrations shift to `V5` RefData, `V6` FX Deals, `V10` Wave 2B Limits)*.

## 5. Consequences & Migration Plan
- **Trade-offs:** Outbox rows remain `PENDING` / `ARCHIVED_MVP` until Wave 3 consumer relay activates.
- **Follow-up tasks:** Implement `IdempotencyService` and `OutboxEventWriter` in Phase 2.

### Addendum (`2026-12-19` — Wave 3A Scheduled Purge & Outbox Relay)
- Implemented `SchedulingConfig` (`tfx.scheduling.enabled`, default `true` in runtime / `false` in tests), `IdempotencyPurgeJob` (default `enabled=true`, bounded batched `DELETE` per short transaction using `idx_idempotency_records_expires_at`), and `OutboxRelayJob` / `OutboxRelayService` (`FOR UPDATE SKIP LOCKED`, `PUBLISH` via `OutboxEventPublisher` port or `ARCHIVE` to `ARCHIVED_MVP`, exponential backoff retry to `FAILED`, `className`-only `last_error`, MDC `traceId` restoration, bounded Micrometer `outcome` tags).
- `tfx.outbox.relay.enabled` defaults to **`false`** until a downstream broker/consumer is connected, preserving `PENDING` rows without premature consumption.
- When introducing a remote HTTP/broker publisher in Wave 3B/4, add a forward-only Flyway migration (`V14+`) for two-phase lease (`lease_until_utc` / `PROCESSING`) so DB row locks are never held across remote I/O.
