---
trigger: model_decision
description: Apply when creating, editing, reviewing, or testing any file under frontend/** (React, TypeScript, Tailwind CSS v4, Vite, Vitest, OpenAPI client).
---
# Frontend Scoped Rule (Antigravity)

1. Read and strictly obey `frontend/AGENTS.md` before modifying any file under `frontend/`.
2. Load only the relevant reference(s) from `.agents/skills/frontend-patterns/SKILL.md` (`architecture`, `api-error-security`, `styling-fluent`, `testing`).
3. Never hand-edit `frontend/src/api/generated/`; regenerate via `frontend/package.json` (`generate:openapi`) after approved OpenAPI changes.
