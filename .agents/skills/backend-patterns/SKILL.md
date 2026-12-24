---
name: backend-patterns
description: Backend coding patterns for Java 17, Spring Boot 3.x modular monolith layering, JPA/Flyway, security/telemetry, and testing. Load on demand when editing backend/.
---

# Backend Patterns

First follow `backend/AGENTS.md`; verify versions, profiles, and behavior against `backend/pom.xml`, `.github/workflows/`, and nearby source/tests.

Load ONLY the reference(s) relevant to the current task:

| Concern | Reference |
|---|---|
| Vertical package layout, acyclic DAG, Correct vs. Wrong | `references/layering.md` |
| DTOs, `BigDecimal`/UTC, `@Transactional`, `@Version`, JPQL, Flyway | `references/jpa-flyway.md` |
| AuthZ/Anti-IDOR, RFC 7807, PII masking, idempotency, telemetry | `references/security-telemetry.md` |
| Unit/Slice/Persistence tests, boundary guards, Do/Don't table | `references/testing.md` |
| SpotBugs, suppressions, CI advisory caveats & remediation rules | `references/static-analysis.md` |
