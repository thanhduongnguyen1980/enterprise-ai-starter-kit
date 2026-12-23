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
- **Rolling File Policy (`backend/src/main/resources/application.yml` — Spring Boot 3.4 built-in Logback):**
  - Default (local / VM): emits ECS JSON to `stdout` and a single daily + size-capped rolling file (`TFX_LOG_FILE=logs/tfx-backend.log` -> `logs/tfx-backend.log.YYYY-MM-DD.%i.gz`, `50MB`/file, `30` days retention, `2GB` total cap).
  - Container / K8s (`TFX_LOG_FILE=` empty): disables file logging automatically and emits ECS JSON to `stdout` only.
  - Automated tests (`backend/src/test/resources/logback-test.xml`): console-only output with zero log file generation.

## 2. Distributed Tracing (OpenTelemetry)
- Propagate W3C Trace Context (`traceparent`, `tracestate`) across all inbound HTTP, outbound `RestClient`/`WebClient`, async executors, and message brokers.
- Include `traceId` in RFC 7807 error responses for rapid support/incident correlation. Never attach raw sensitive payloads to span attributes.
- **Render Container Export (`backend/Dockerfile` + `backend/entrypoint.sh`):**
  - Embeds pinned `opentelemetry-javaagent.jar` (`v2.34.0`, verified via SHA-256 at Docker build time; fixes `CVE-2026-54704` & `CVE-2026-54712`) exporting Logs/Metrics/Traces over `http/protobuf` directly to **Grafana Cloud OTLP** (Render Log Streams does not accept Grafana Cloud directly, and Render Metrics Streams requires Pro+).
  - `ENABLE_OTEL_AGENT` defaults to `true`; `entrypoint.sh` loads OTel-only variables (`ENABLE_OTEL_AGENT`, `OTEL_*`) safely from Render Secret File `/etc/secrets/render-OTEL.env` (override path via `OTEL_ENV_FILE`; app vars like `TFX_*` stay in Render env vars) and skips `-javaagent` automatically when disabled (`false`) or when no `OTEL_EXPORTER_OTLP_*ENDPOINT` is set (avoiding `localhost:4318` retry spam).
  - Render Free 512MB memory profile: `-XX:+UseSerialGC -Xms64m -Xmx192m -XX:MaxMetaspaceSize=160m -XX:ReservedCodeCacheSize=48m -XX:MaxDirectMemorySize=32m -XX:+ExitOnOutOfMemoryError`, queue caps `512`, `OTEL_TRACES_SAMPLER_ARG=0.1`, `OTEL_METRIC_EXPORT_INTERVAL=60000`. Keep `TFX_LOG_FILE=` (empty) so container stdout remains ECS JSON for Render live logs.
  - Security: keep `OTEL_INSTRUMENTATION_JDBC_STATEMENT_SANITIZER_ENABLED=true`, never capture `Authorization`/`Cookie`/raw bodies, and store `OTEL_EXPORTER_OTLP_HEADERS` as a Render Secret only.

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
