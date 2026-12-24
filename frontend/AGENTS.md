# Frontend Playbook (`frontend/AGENTS.md`)

> Tier 2 guide for `frontend/` (<= 55 lines). Truth sources: `frontend/package.json`, `frontend/vite.config.ts`, `.github/workflows/`.
> Pattern references (load ONLY what matches): `.agents/skills/frontend-patterns/SKILL.md` (`architecture`, `api-error-security`, `styling-fluent`, `testing`).

## 1. Hard Boundaries
- Layout under `frontend/src/`: `api/` (`generated/` + `client.ts`), `components/ui/` (generic primitives only), `features/<domain>/`, `lib/`, `routes/`, `ui-playground/` (DEV-only, lazy-loaded via `import.meta.env.DEV` in `routes/AppRoutes.tsx`).
- Cross-feature imports via public entry points only; never put domain selectors in `components/ui/` or import `ui-playground/` from production code.
- No new npm deps or horizontal folder refactors without Human Approval (`AGENTS.md` §5).

## 2. Critical Invariants (Details in `frontend-patterns/references/*`)
- **OpenAPI:** never hand-edit `src/api/generated/`; regenerate via `npm --prefix frontend run generate:openapi` (or `mvnw -pl frontend validate -Popenapi`) after approved YAML edits.
- **Types & Precision:** no `any`/`@ts-ignore`/unvalidated `as`; keep money inputs as strings (no JS float math).
- **Errors & States:** normalize all caught errors with `toProblemDetail(...)` (`src/lib/problemDetailMapper.ts`); handle `loading`, `error`, `empty`, `success`.
- **UI:** **Fluent 2 + Tailwind CSS v4** — before creating/refactoring any view, read `references/styling-fluent.md` and check `src/ui-playground/` (`/ui-playground` in DEV). No raw `<input>`/`<select>`, legacy `@fluentui/react` v8, or raw Tailwind palette colors.
- **Security & A11y:** no `dangerouslySetInnerHTML` on untrusted data, no tokens in `localStorage`/`sessionStorage`, keep WCAG AA semantics.

## 3. Narrow Verification Commands (Offline, No Parallel Full Suites)
- Typecheck: `npm --prefix frontend run typecheck`
- Lint: `npm --prefix frontend run lint`
- Single test: `npm --prefix frontend run test -- src/features/<feature>/__tests__/<File>.test.tsx`
- All tests: `npm --prefix frontend run test`
- Build: `npm --prefix frontend run build` (or `./mvnw -B -o -pl frontend package` / `.\mvnw.cmd` on Windows)
- **Advisory CI caveat:** `npm audit --audit-level=high` runs with `continue-on-error: true` in `.github/workflows/ci.yml` (and only when `run-security=true`). Never claim a green CI job means zero npm vulnerabilities; run and report `npm --prefix frontend audit` directly when auditing security.
