---
applyTo: "backend/**"
---
# Auto-Loaded Backend Guardrails (Copilot Path Hook)

You are editing backend code. Before writing or modifying any file:
1. Read and strictly obey `backend/AGENTS.md` (vertical package layout, Java 17 / Spring Boot 3.x patterns, Flyway rules, RFC 7807, BigDecimal, testing).
2. Apply `.agents/roles/dev.md` together with `.agents/skills/karpathy-guidelines/SKILL.md` and `.agents/skills/ponytail-enterprise/SKILL.md`.
3. Consult `docs/standards/api-and-db-standards.md` for OpenAPI/RFC 7807/Flyway contracts and `docs/security/security-baseline.md` + `docs/standards/observability-standards.md` for AuthZ/IDOR, masking, logging, metrics, and audit trails.
