---
trigger: model_decision
description: Apply when creating, editing, reviewing, or testing any file under frontend/** (React, TypeScript, Fluent 2 @fluentui/react-components, Tailwind CSS v4, Vite, Vitest, OpenAPI client).
---
# Frontend Scoped Rule (Antigravity)

1. Read and obey `frontend/AGENTS.md` before editing `frontend/`.
2. Load only relevant reference(s) from `.agents/skills/frontend-patterns/SKILL.md`.
3. Never hand-edit `frontend/src/api/generated/`; regenerate via `frontend/package.json` (`generate:openapi`) after approved OpenAPI changes.
