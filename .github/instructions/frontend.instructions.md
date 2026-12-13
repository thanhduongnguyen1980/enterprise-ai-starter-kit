---
applyTo: "frontend/**"
---
# Auto-Loaded Frontend Guardrails (Copilot Path Hook)

You are editing frontend code. Before writing or modifying any file:
1. Read and strictly obey `frontend/AGENTS.md` (folder structure, OpenAPI codegen rules, strict TypeScript, Vitest, RFC 7807 mapping, XSS/a11y).
2. Apply `.agents/roles/dev.md` together with `.agents/skills/karpathy-guidelines/SKILL.md` and `.agents/skills/ponytail-enterprise/SKILL.md`.
3. Never hand-edit generated OpenAPI client files under `frontend/src/api/generated/`; regenerate via the script in `frontend/package.json`.
