# Backend Security, Error Contracts & Telemetry Patterns

## 1. Error Handling (RFC 7807 `application/problem+json`)
- Throw typed domain exceptions in `domain/` using HTTP-free `DomainErrorCategory` + module `ErrorCode` (never `HttpStatus`).
- Map centrally in `GlobalExceptionHandler` (`@RestControllerAdvice`, `@Order(HIGHEST_PRECEDENCE)`) to canonical `ProblemDetail` matching `docs/standards/api-and-db-standards.md`.
- Never leak stack traces, internal class names, or SQL fragments in API responses.

## 2. Authorization, Anti-IDOR & RBAC Governance
- Enforce BOTH `@PreAuthorize` authority/role gates AND object-level tenant/owner/desk verification in `application/` services (`docs/security/security-baseline.md`).
- Follow active RBAC & Permission-Level SoD policies referenced in `project-profile.yaml` (`active_governance`): deny-by-default server-side authorization, zero hardcoded ad-hoc authorities outside the approved catalog, immutable audit trails.

## 3. PII Redaction, Idempotency & Telemetry
- **Audit Redaction:** Every `audit_events` payload MUST pass through `MaskingUtils.sanitizeAuditMetadata(...)` (recursively masks emails, person names, confidential identifiers, and redacts secret/token keys). Never log passwords, JWTs, refresh tokens, or unmasked PII.
- **Transactions on Security/Domain Failures:** For audit or lockout writes that must persist even when throwing an exception, use `DatabaseAuditEventPublisher` (`REQUIRES_NEW`) or explicit `noRollbackFor`.
- **Idempotency:** Mutating retryable `POST` endpoints enforce `Idempotency-Key` per `docs/standards/api-and-db-standards.md`.
- **Logging & Metrics:** Emit structured JSON logs with W3C `traceId`. Use bounded enum tags ONLY in Micrometer — **never** `userId`, `accountId`, `txId`, or `traceId` (`docs/standards/observability-standards.md`).
