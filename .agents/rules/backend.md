---
trigger: model_decision
description: Apply when creating, editing, reviewing, or testing any file under backend/** (Java, Spring Boot, JPA, Flyway, Maven).
---
# Backend Scoped Rule (Antigravity)

1. Read and strictly obey `backend/AGENTS.md` before modifying any file under `backend/`.
2. Load only the relevant reference(s) from `.agents/skills/backend-patterns/SKILL.md` (`layering`, `jpa-flyway`, `security-telemetry`, `testing`, `static-analysis`).
3. Check `.agents/local-env.md` and `backend/pom.xml` before running Maven commands or Testcontainers.
