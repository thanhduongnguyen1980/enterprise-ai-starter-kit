---
applyTo: "frontend/**"
---
# Auto-Loaded Frontend Guardrails (Copilot Path Hook)

1. Read and obey `frontend/AGENTS.md` and load only relevant reference(s) from `.agents/skills/frontend-patterns/SKILL.md`.
2. Apply `.agents/roles/dev.md` (load `ponytail-enterprise` only for refactors, deps, or bloat reviews).
3. Never hand-edit `frontend/src/api/generated/`; regenerate via `frontend/package.json` (`generate:openapi`) after approved OpenAPI changes.
