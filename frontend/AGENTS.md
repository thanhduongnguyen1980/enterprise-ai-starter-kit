# Frontend Coding Playbook (`frontend/AGENTS.md`)

> **Tier 2 Scoped Executable Guide** — Active when working under `frontend/`.
> Truth sources: `frontend/package.json`, `frontend/vite.config.ts`, `.github/workflows/`, `docs/architecture/openapi/`.

## 1. Standard Folder Layout (Follow Strictly)
```text
frontend/src/
├── api/
│   ├── generated/      # AUTO-GENERATED from OpenAPI. NEVER hand-edit!
│   └── client.ts       # Shared HTTP wrapper (baseURL, auth/CSRF, trace header, RFC 7807 parser)
├── components/
│   └── ui/             # Reusable presentational primitives (Button, Input, Modal, ErrorBanner)
├── features/
│   └── <feature>/      # e.g., transfers/, fx-deals/
│       ├── api/        # Server-state hooks (useTransferQuery, useCreateTransferMutation)
│       ├── components/ # Feature-scoped UI components & forms
│       ├── types.ts    # UI-only view models (reuse generated OpenAPI types for wire payloads)
│       └── __tests__/  # Vitest + React Testing Library tests
├── lib/                # Pure utilities (formatMoney, formatUtcDate, problemDetailMapper)
└── routes/             # Route definitions & auth guards
```

## 2. Concrete React 18 & TypeScript 5 Patterns
- **OpenAPI Codegen Discipline:** When backend OpenAPI YAML changes, regenerate via the script in `frontend/package.json` (e.g., `npm run generate:openapi`), never edit `src/api/generated/` manually, and inspect the git diff.
- **Strict TypeScript:** Avoid `any`, `@ts-ignore`, and unvalidated type assertions (`as Foo`). Any unavoidable escape hatch MUST include `// shortcut: <reason>, <limit>`.
- **Server State vs UI State:** Keep API fetching/caching/invalidation inside `features/<feature>/api/` hooks. Presentational components accept typed props and emit callbacks.
- **Forms & Financial Precision:** Keep monetary input values as strings until validated and submitted to backend (never perform currency math in JS `Number` floats).
- **Error Mapping (RFC 7807):** Parse `application/problem+json` centrally in `api/client.ts` to extract `title`, `detail`, `traceId` (display reference ID for support), and field-level `errors` mapped onto form inputs.
- **UI States & Accessibility:** Every async view MUST explicitly handle `loading`, `error`, `empty`, and `success` states. Prefer native HTML semantics (`<button>`, `<label htmlFor>`, `<dialog>`) over clickable `<div>` elements.
- **Styling (Tailwind CSS v4):** Configured natively via `@tailwindcss/vite` and `src/index.css` (`@import "tailwindcss";`, no `tailwind.config.js` or PostCSS config needed).
  - Use utility classes directly; avoid inline `style={{}}` for static styling and avoid custom CSS files outside `src/index.css`.
  - Follow a consistent enterprise palette: neutral `slate-*` surfaces/text, primary `blue-700`/`blue-800` actions, semantic status `emerald-*` (success), `amber-*` (warning/pending), and `red-*` (danger/error) with WCAG AA contrast.
  - Centralize shared focus rings (`focus-visible:outline-none focus-visible:ring-2`), disabled states, and form validation borders inside `src/components/ui/` primitives (`Button`, `Input`, `ErrorBanner`).
  - Apply mobile-first responsive utilities (`sm:`, `md:`, `lg:`) and `tabular-nums` for monetary amounts, FX rates, and timestamps.
- **Security:** Never use `dangerouslySetInnerHTML` with untrusted content; never store sensitive tokens/secrets in `localStorage` when HTTP-only cookie/BFF auth is configured; never commit API keys in `.env`.

## 3. Do / Don't Quick Reference
| Avoid (Don't) | Do Instead |
|---|---|
| Editing files under `src/api/generated/` | Update OpenAPI YAML -> regenerate client via `package.json` script |
| Using `jest.fn()` or Jest matchers | Use **Vitest** (`vi.fn()`, `vi.spyOn()`) per `vite.config.ts` |
| Currency arithmetic in JS floats (`0.1 + 0.2`) | Format backend strings; keep financial calculations server-side |
| Swallowing API errors with generic "Failed" | Parse RFC 7807 `ProblemDetail`, map field errors, display `traceId` |
| Installing a new npm package for simple UI | Reuse `components/ui/` or native HTML5 / browser APIs first |

## 4. Testing & Narrow Verification Commands
- Use **Vitest** + **React Testing Library**; test user-visible behavior (roles, labels, error banners, API states), not internal component implementation details.
- If a test script passes `--update` for snapshots, inspect `git diff` immediately for unintended snapshot churn.
- **Commands (verify exact script names in `frontend/package.json`):**
  - Typecheck: `npm --prefix frontend run typecheck`
  - Single test file: `npm --prefix frontend run test -- src/features/<feature>/__tests__/<File>.test.tsx`
  - Lint: `npm --prefix frontend run lint`
