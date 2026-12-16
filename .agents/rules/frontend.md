---
trigger: model_decision
description: Apply when creating, editing, reviewing, or testing any file under frontend/** (React, TypeScript, Fluent 2 @fluentui/react-components, Tailwind CSS v4, Vite, Vitest, OpenAPI client).
---
# Frontend Scoped Rule (Antigravity)

1. Read and strictly obey `frontend/AGENTS.md` before modifying any file under `frontend/`.
2. Load only the relevant reference(s) from `.agents/skills/frontend-patterns/SKILL.md` (`architecture`, `api-error-security`, `styling-fluent`, `testing`).
3. Enforce **Fluent 2 + Tailwind CSS v4 Coexistence**: reuse `frontend/src/components/ui/` and `@fluentui/react-components` / `@fluentui/react-icons` (no raw `<input>`/`<select>` or legacy `@fluentui/react` v8); check living examples under `frontend/src/ui-playground/` (`/ui-playground` in DEV).
4. Never hand-edit `frontend/src/api/generated/`; regenerate via `frontend/package.json` (`generate:openapi`) after approved OpenAPI changes.
