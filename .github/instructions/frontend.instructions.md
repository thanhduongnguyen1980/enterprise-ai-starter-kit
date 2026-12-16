---
applyTo: "frontend/**"
---
# Auto-Loaded Frontend Guardrails (Copilot Path Hook)

You are editing frontend code. Before writing or modifying any file:
1. Read and obey `frontend/AGENTS.md` and load `.agents/skills/frontend-patterns/SKILL.md` references relevant to the task.
2. Enforce **Fluent 2 + Tailwind CSS v4 Coexistence**: use `src/components/ui/` and `@fluentui/react-components` + `@fluentui/react-icons` for controls/icons/spinners/overlays alongside Tailwind layout/hairlines (never legacy `@fluentui/react` v8 or raw `<input>`/`<select>` in features).
3. Apply `.agents/roles/dev.md` with `karpathy-guidelines` and `ponytail-enterprise` skills.
4. Never hand-edit `frontend/src/api/generated/`; regenerate via `frontend/package.json` (`generate:openapi`) after approved OpenAPI changes.
