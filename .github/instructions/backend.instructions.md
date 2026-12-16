---
applyTo: "backend/**"
---
# Auto-Loaded Backend Guardrails (Copilot Path Hook)

You are editing backend code. Before writing or modifying any file:
1. Read and obey `backend/AGENTS.md` and load `.agents/skills/backend-patterns/SKILL.md` references relevant to the task.
2. Apply `.agents/roles/dev.md` with `karpathy-guidelines` and `ponytail-enterprise` skills.
3. Verify build/test commands against `backend/pom.xml`, `.github/workflows/`, and `.agents/local-env.md`.
