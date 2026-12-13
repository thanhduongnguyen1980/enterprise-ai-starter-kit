---
name: observability-engineering
description: Standards for structured JSON logging, OpenTelemetry W3C tracing, RED/USE metrics, high-cardinality guardrails, and immutable audit trails.
---

# Observability & Audit Engineering Skill

## 1. Three Pillars + Audit Trail
- **Structured Logs (JSON):** Include `timestamp` (UTC ISO-8601), `level`, `service`, `traceId`, `spanId`, `event`, and safe business context. Keep operational logs separate from security/business audit streams.
- **Distributed Tracing (OpenTelemetry):** Propagate W3C `traceparent` across all inbound/outbound HTTP and messaging hops. Add low-cardinality business attributes only (`operation.type`, `http.route`).
- **Metrics (RED/USE):** Track Rate, Errors, and Duration for APIs and downstream calls.
  - **High-Cardinality Guardrail:** NEVER put unbounded values (`userId`, `accountId`, `transactionId`, `traceId`, raw URLs with IDs) into metric labels/tags.
- **Immutable Audit Trail:** For compliance-sensitive state mutations, record `who` (actor/subject), `when` (UTC), `what` (action + entity ID + before/after summary without secrets), `outcome`, and `traceId` in an append-only store/stream.

## 2. Privacy Guardrail
Never emit passwords, JWTs, API keys, CVV/PIN, full PAN, or raw unmasked PII into logs, traces, or metrics.
