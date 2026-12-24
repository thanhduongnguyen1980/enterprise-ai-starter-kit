---
id: RFC-XXX
title: "<Short Interface Contract Title>"
target_system: "<External System Name>"
interface_type: synchronous_rest # synchronous_rest | asynchronous_event | hybrid
status: proposed # proposed | in_review | accepted | implemented | rejected
state_label: "[PROPOSED]" # [PROPOSED] | [TARGET] | [CURRENT]
date: YYYY-MM-DD
owner: "<Architect / Team>"
related_adrs: []
---

# RFC-XXX: `<Short Interface Contract Title>`

> **Contract status:** Draft interface proposal — not evidence of a live integration. Update `status` and `state_label` as lifecycle gates complete.

## 1. Business Context & Consumer Need

- What TFX business workflow requires this external integration?
- Owning TFX module (`fxdeal`, `auth`, `limit`, etc.) and domain port interface (`domain/`).

## 2. Interface Contract

### 2.1 Synchronous REST Contract *(if applicable)*
- Endpoints, HTTP methods, request/response schemas (OpenAPI link or concise JSON examples).
- Error contract: RFC 7807 `application/problem+json`, idempotency key header (`Idempotency-Key` per `ADR-0005`), retryability rules.

### 2.2 Asynchronous Event Contract *(if applicable)*
- Event name, envelope (e.g., CloudEvents / outbox payload), partitioning key, ordering, deduplication key, dead-letter policy.

## 3. Data Mapping & Anti-Corruption Boundary

| External Field | TFX Domain Field | Type / Precision (e.g. `BigDecimal` string, UTC ISO-8601) | Notes / PII Classification |
|---|---|---|---|

## 4. Security, Compliance & Audit

- AuthN/AuthZ mechanism (mTLS, OAuth2/OIDC, signed webhooks), secret storage, least-privilege scopes.
- PII masking (`MaskingUtils`), audit trail requirements, and data retention.

## 5. Non-Functional Requirements & Failure Handling

- Timeouts, retry/backoff, circuit breaker, SLA/latency targets, and degraded-mode behavior.
- Never hold DB `@Transactional` locks across remote calls (`backend/AGENTS.md`).

## 6. Verification & Rollout

- Contract tests (WireMock / fixture schemas), rollback plan, and OpenShift/Render/Vercel config keys.
- Open questions & approval sign-off checklist.
