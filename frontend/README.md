# Frontend Application (`tfx-frontend`)

React 18 + TypeScript 5 SPA built with Vite 6, Microsoft Fluent 2 (`@fluentui/react-components` v9) + Tailwind CSS v4, and Vitest.

> For module boundaries, UI invariants, and AI rules, read [AGENTS.md](./AGENTS.md). For styling conventions, see [.agents/skills/frontend-patterns/references/styling-fluent.md](../.agents/skills/frontend-patterns/references/styling-fluent.md).

## Prerequisites

- Node.js 20+ and npm (matching `.github/workflows/ci.yml`)
- Optional: Maven Wrapper from repo root for integrated OpenAPI generation and packaging

## Run Locally

From the repository root (PowerShell):

```powershell
# Install dependencies (once)
npm --prefix frontend ci

# Start Vite dev server (default http://localhost:5173)
.\mvnw.cmd -pl frontend validate -Pdev
# or: npm --prefix frontend run dev
```

In development builds, the living Fluent 2 + Tailwind v4 UI reference is available at `/ui-playground` (`src/ui-playground/`).

## OpenAPI Client Generation

`src/api/generated/tfx-v1.d.ts` is auto-generated from `docs/architecture/openapi/tfx-v1.yaml`. **Never edit generated files by hand.** After approved OpenAPI YAML edits, regenerate and review the diff:

```powershell
npm --prefix frontend run generate:openapi
# or: .\mvnw.cmd -pl frontend validate -Popenapi
```

## Verify (Do Not Run Full Suites Concurrently With Backend)

```powershell
npm --prefix frontend run typecheck
npm --prefix frontend run lint
npm --prefix frontend run test
npm --prefix frontend run build
```

> In `.github/workflows/ci.yml`, `npm audit --audit-level=high` runs with `continue-on-error: true`. Run `npm --prefix frontend audit` directly when performing security checks.
