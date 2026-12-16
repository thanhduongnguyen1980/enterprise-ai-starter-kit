# Frontend Coding Playbook (`frontend/AGENTS.md`)

> **Tier 2 Scoped Executable Guide** — Active when working under `frontend/`. Keep ≤ 55 lines.
> Truth sources: `frontend/package.json`, `frontend/vite.config.ts`, `.github/workflows/`, `docs/architecture/openapi/`, and nearby source/tests.

## 1. On-Demand Pattern References
Load ONLY the relevant reference from `.agents/skills/frontend-patterns/references/`:
- `architecture.md` — vertical feature folder layout, feature boundary law, component sizing, Correct vs. Wrong
- `api-error-security.md` — OpenAPI codegen, strict TypeScript, RFC 7807 `problemDetailMapper`, money strings, security & a11y
- `styling-fluent.md` — Tailwind CSS v4 Microsoft Fluent Minimalist design system, banned/allowed utilities, layout primitives
- `testing.md` — Vitest + React Testing Library rules and Do/Don't quick reference

## 2. Hard Architecture & Boundary Constraints
- **Vertical Feature Layout:** Organize under `frontend/src/` into `api/` (`generated/` + `client.ts`), `components/ui/` (generic presentational primitives ONLY), `features/<domain>/` (`types.ts`, `api/`, `components/`, `__tests__/`), `lib/` (pure utilities), `routes/` (App Shell & routing), and `ui-playground/` (DEV-only living UI reference tree-shaken in production).
- **Feature Boundary Law:** Cross-feature imports are allowed ONLY via another feature's explicit public entry points. Never put feature-specific business selectors inside `components/ui/`, and never import `ui-playground/` from production modules (only lazy-loaded in `routes/AppRoutes.tsx` behind `import.meta.env.DEV`).
- **No Unilateral Architecture Changes:** Do NOT add npm dependencies or collapse vertical features into horizontal layer folders without Human Approval (`AGENTS.md` §5).

## 3. Core Implementation Guardrails
- **OpenAPI Codegen:** Never hand-edit `src/api/generated/`. Regenerate via `.\mvnw.cmd -pl frontend validate -Popenapi` (or `npm --prefix frontend run generate:openapi`) only after approved OpenAPI YAML changes, and inspect the diff.
- **Strict TypeScript & Financial Precision:** Avoid `any`, `@ts-ignore`, and unvalidated casts (`as Foo`); parse DOM/select values with runtime allowlists. Keep monetary inputs as strings (never do currency math in JS floats).
- **Errors & Async States:** Normalize ALL caught errors with `toProblemDetail(...)` from `src/lib/problemDetailMapper.ts` (never swallow network errors). Every async view MUST handle `loading`, `error`, `empty`, and `success`.
- **Styling & Living Reference (`styling-fluent.md` + `src/ui-playground/`):** Production uses **Fluent 2 + Tailwind CSS v4 Coexistence** (`<FluentProvider theme={webLightTheme}>`, `@fluentui/react-components`, `@fluentui/react-icons` for interactive controls/icons alongside Tailwind layout/hairlines). Before creating/refactoring any view: (1) Read `.agents/skills/frontend-patterns/references/styling-fluent.md`; (2) Inspect matching patterns in `src/ui-playground/` (`/design-system`, `/layouts`, `/pages` via DEV `/ui-playground`); (3) Build flat `1px` hairlines (`border-slate-200`, `divide-y`/`divide-x`), NO card soup (`shadow-*` banned on static blocks; allowed only on floating overlays), and `tabular-nums` for numbers/rates/timestamps; (4) Self-audit zero `banned utilities`.
- **Security & A11y:** Never use `dangerouslySetInnerHTML` with untrusted content; never store access tokens/secrets in `localStorage`/`sessionStorage`; prefer native HTML semantics and WCAG AA contrast.

## 4. Narrow Verification Commands (Windows PowerShell, Offline)
Respect `.agents/local-env.md` (no parallel full suites). Prefer `frontend/package.json` if scripts change:
- Typecheck: `npm --prefix frontend run typecheck`
- Lint: `npm --prefix frontend run lint`
- Single test file: `npm --prefix frontend run test -- src/features/<feature>/__tests__/<File>.test.tsx`
- All tests: `npm --prefix frontend run test`
- Full verification & build: `.\mvnw.cmd -B -o -pl frontend package`
