# Observability & Immutable Audit Standards

## 1. Canonical Structured JSON Logging
- Output single-line JSON logs to stdout/stderr containing at minimum:
```json
{
  "timestamp": "2026-12-14T08:30:00.123Z",
  "level": "INFO",
  "service": "fx-service",
  "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
  "spanId": "00f067aa0ba902b7",
  "event": "deal_approved",
  "entityId": "8f14e45f-ceea-467f-a8fa-3b2a9d22c001",
  "outcome": "SUCCESS"
}
```
- Mask or omit all `Restricted` and `Confidential` fields before serialization (see `docs/security/security-baseline.md`). Keep operational logs separate from compliance audit streams.

## 2. Distributed Tracing (OpenTelemetry)
- Propagate W3C Trace Context (`traceparent`, `tracestate`) across all inbound HTTP, outbound `RestClient`/`WebClient`, async executors, and message brokers.
- Include `traceId` in RFC 7807 error responses for rapid support/incident correlation. Never attach raw sensitive payloads to span attributes.

## 3. Metrics (RED / USE) & High-Cardinality Guardrail
- Export Micrometer/Prometheus metrics for Request Rate, Error Rate, Latency histograms, DB connection pool saturation, and JVM memory/GC.
- **Allowed Tags (Strictly Bounded):** `http.route` (templated path `/api/v1/deals/{id}`, NEVER raw URI with IDs), `status_class` (`2xx`/`4xx`/`5xx`), `outcome` (`success`/`error`), `dependency`, `error_code`.
- **BANNED Tags (High-Cardinality — Causes Prometheus OOM):** `userId`, `customerId`, `accountId`, `transferId`, `traceId`, `email`, raw exception message.

## 4. Immutable Audit Trail DDL (Append-Only)
Persist compliance-critical mutations to an append-only table/stream (app DB role receives `INSERT` and `SELECT` only — zero `UPDATE`/`DELETE` grants):
```sql
CREATE TABLE audit_events (
    event_id        UUID PRIMARY KEY,
    occurred_at_utc TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    actor_id        VARCHAR(128) NOT NULL,
    actor_role      VARCHAR(64)  NOT NULL,
    action          VARCHAR(64)  NOT NULL, -- e.g., DEAL_APPROVED, LIMIT_UPDATED
    resource_type   VARCHAR(64)  NOT NULL,
    resource_id     VARCHAR(128) NOT NULL,
    outcome         VARCHAR(16)  NOT NULL, -- SUCCESS | DENIED | FAILED
    trace_id        VARCHAR(64)  NOT NULL,
    redacted_diff   JSONB        NOT NULL  -- masked/safe before-after summary, ZERO secrets
);

CREATE INDEX idx_audit_events_resource ON audit_events (resource_type, resource_id, occurred_at_utc DESC);
CREATE INDEX idx_audit_events_trace_id ON audit_events (trace_id);
```
