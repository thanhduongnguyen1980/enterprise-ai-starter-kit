---
applyTo: "frontend/**"
---
# Auto-Loaded Frontend Guardrails (Copilot Path Hook)

You are editing frontend code. Before writing or modifying any file:
1. Read and obey `frontend/AGENTS.md` and load `.agents/skills/frontend-patterns/SKILL.md` references relevant to the task.
2. Apply `.agents/roles/dev.md` with `karpathy-guidelines` and `ponytail-enterprise` skills.
3. Never hand-edit `frontend/src/api/generated/`; regenerate via `frontend/package.json` (`generate:openapi`) after approved OpenAPI changes.
