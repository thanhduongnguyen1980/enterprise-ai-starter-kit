# Frontend Coding Playbook (`frontend/AGENTS.md`)

> **Tier 2 Scoped Executable Guide** — Active when working under `frontend/`.
> Truth sources: `frontend/package.json`, `frontend/vite.config.ts`, `.github/workflows/`, `docs/architecture/openapi/`, and `docs/refactoring/TARGET_ARCHITECTURE.md`.

## 1. Standard Folder Layout (Follow Strictly)
```text
frontend/src/
├── api/
│   ├── generated/      # AUTO-GENERATED from OpenAPI (tfx-v1.d.ts). NEVER hand-edit!
│   └── client.ts       # Shared HTTP wrapper (RAM JWT, credentials:include, W3C traceparent, single-flight 401 refresh, RFC 7807 parser)
├── components/
│   └── ui/             # Reusable presentational primitives ONLY (Button, Input, Modal, StatusBadge, ErrorBanner — zero feature business logic)
├── features/
│   ├── auth/           # Authentication, profile, active sessions (api/authApi.ts, api/useSessions.ts, context/AuthProvider.tsx, components/, types.ts, __tests__/)
│   ├── users/          # Admin User Management (api/usersApi.ts, api/useUserDirectory.ts, api/useUserDetail.ts, components/, types.ts, __tests__/)
│   ├── audit/          # Standalone Audit Trail (api/auditApi.ts, api/useAuditEvents.ts, components/AuditEventsTable.tsx, types.ts, __tests__/)
│   └── <feature>/      # Future vertical domains (e.g., reference-data/, fx-deals/)
├── lib/                # Pure utilities (formatMoney, formatUtcDate, problemDetailMapper)
└── routes/             # App Shell & routing (AppLayout, AppRoutes, ProtectedRoute, RouterContext)
```
- **Feature Boundary Law:** Each business capability owns its own `types.ts`, `api/` functions & custom hooks, `components/`, and `__tests__/`. Cross-feature consumption is allowed ONLY through another feature's explicit public entry points (e.g., `useAuth` from `features/auth`, `AuditEventsTable` from `features/audit`).
- **No Unilateral Architecture Changes:** AI agents MUST NOT add npm dependencies (e.g., React Router, TanStack Query, UI libraries) or collapse features into horizontal layer folders without explicit human approval.

## 2. Concrete React 18 & TypeScript 5 Patterns
- **OpenAPI Codegen Discipline:** When approved backend OpenAPI YAML changes, regenerate via `.\mvnw.cmd -pl frontend validate -Popenapi` (or `npm --prefix frontend run generate:openapi`), never edit `src/api/generated/` manually, and inspect the git diff.
- **Strict TypeScript:** Avoid `any`, `@ts-ignore`, and unvalidated type assertions (`as Foo`). Parse DOM/select string values with explicit runtime allowlists (e.g., `parseUserStatusFilter`, `parseUserSortOption`). Any unavoidable escape hatch MUST include `// shortcut: <reason>, <limit>`.
- **Server State vs UI State & Component Size:**
  - Keep API fetching and reload state inside `features/<feature>/api/use*.ts` custom hooks (`useSessions`, `useUserDirectory`, `useUserDetail`, `useAuditEvents`).
  - Keep modal/page containers thin by splitting distinct tabs or workflows into focused child components (e.g., `UserDetailModal` delegates to `UserProfileTab`, `UserRolesTab`, `UserSecurityTab`, `UserSessionsTab`, and `AuditEventsTable`). Avoid God components with > 10 `useState` hooks.
  - Use `useAuth().hasAuthority(...)` for authority gates and `clearSession(...)` when a session is already revoked server-side (avoid redundant `POST /logout` calls).
- **Forms & Financial Precision:** Keep monetary input values as strings until validated and submitted to backend (never perform currency math in JS `Number` floats).
- **Error Mapping (RFC 7807):**
  - Parse `application/problem+json` centrally in `api/client.ts`.
  - Normalize ALL caught errors with `toProblemDetail(...)`, `createNetworkProblem(...)`, and `createClientValidationProblem(...)` from `src/lib/problemDetailMapper.ts`. **Never** silently swallow non-`ApiProblemError` network errors.
- **UI States & Accessibility:** Every async view MUST explicitly handle `loading`, `error`, `empty`, and `success` states. Prefer native HTML semantics (`<button>`, `<label htmlFor>`, `role="dialog"`, `aria-modal="true"`) and reuse `components/ui/Modal` & `StatusBadge`. Never leak internal backend class names into user-facing UI copy.
- **Styling (Tailwind CSS v4 — Microsoft Fluent Minimalist):** Configured natively via `@tailwindcss/vite` and `src/index.css` (`@import "tailwindcss";`, no `tailwind.config.js`).
  - **Flat & Hairline Hierarchy (NO Card Soup):** Do NOT wrap sections, KPIs, or form groups in standalone cards with drop shadows. Separate blocks using `1px` borders (`border-slate-200`), `divide-y`/`divide-x divide-slate-200`, and subtle surface contrast (`bg-slate-50` canvas vs `bg-white` workspace).
  - **Banned vs. Allowed Utilities:**
    - *Banned on layout containers:* `shadow`, `shadow-sm/md/lg/xl/2xl` (allowed ONLY on floating `Modal` dialogs, dropdowns, and tooltips), `rounded-xl/2xl/3xl`, and decorative gradients.
    - *Required:* Sharp/subtle corners (`rounded` 4px for buttons/inputs/badges, `rounded-md` 6px max for main panels, `rounded-none` for full-bleed tables/bars), compact enterprise density, and `tabular-nums` for monetary amounts, FX rates, and timestamps.
  - **Palette & Responsive:** Keep existing enterprise palette (`slate-*` surfaces/borders/text, `blue-700`/`blue-800` primary actions, `emerald-*`/`amber-*`/`red-*` semantic states with WCAG AA contrast) and mobile-first responsive utilities (`sm:`, `md:`, `lg:`).
  - **On-Demand Pattern Reference:** Read `frontend/docs/UI_PATTERNS.md` ONLY when creating new views, tables, forms, or refactoring layout structure.
- **Security:** Never use `dangerouslySetInnerHTML` with untrusted content; never store access tokens or secrets in `localStorage`/`sessionStorage`; never commit API keys in `.env`.

## 3. Correct vs Wrong Code Organization Examples
- **Audit Events Ownership**
  - **Correct:** Put `listAuditEventsApi`, `useAuditEvents`, and `AuditEventsTable` in `src/features/audit/` and embed `<AuditEventsTable>` inside `UserDetailModal`.
  - **Wrong:** Defining `/api/v1/audit-events` API calls and audit table markup inside `src/features/users/api/usersApi.ts` and `UserDetailModal.tsx`.
- **Error Handling**
  - **Correct:** `catch (err) { setError(toProblemDetail(err, 'Save Failed', 'Could not reach server.', '/api/v1/users')); }`
  - **Wrong:** `catch (err) { if (err instanceof ApiProblemError) setError(err.problem); }` (silently drops network/timeout errors).
- **App Shell vs Routing**
  - **Correct:** Keep header/navigation/sign-out chrome in `src/routes/AppLayout.tsx` and route matching in `src/routes/AppRoutes.tsx`.
  - **Wrong:** Mixing navigation chrome, route switching, and feature-specific state inside one file.
- **Shared UI vs Feature UI**
  - **Correct:** Put generic `Modal` and `StatusBadge` in `src/components/ui/`; put `RoleSelector`/`DeskSelector` in `src/features/users/components/`.
  - **Wrong:** Putting user-role business selectors inside `src/components/ui/`.

## 4. Do / Don't Quick Reference
| Avoid (Don't) | Do Instead |
|---|---|
| Editing files under `src/api/generated/` | Update approved OpenAPI YAML -> regenerate via `.\mvnw.cmd -pl frontend validate -Popenapi` |
| Using `jest.fn()` or Jest matchers | Use **Vitest** (`vi.fn()`, `vi.spyOn()`) per `vite.config.ts` |
| Unvalidated casts (`e.target.value as UserStatus`) | Validate with a runtime parser (`parseUserStatusFilter`) |
| Currency arithmetic in JS floats (`0.1 + 0.2`) | Keep strings in inputs; perform financial calculations server-side |
| Swallowing API/network errors silently | Use `toProblemDetail(...)` + `<ErrorBanner>` showing `errorCode` and `traceId` |
| Installing a new npm package for simple UI/state | Reuse `components/ui/`, custom hooks, or native browser APIs first |
| Wrapping sections/KPIs in `shadow-*` + `rounded-xl` cards | Use flat `bg-white border border-slate-200` panels subdivided by `divide-y` / `divide-x divide-slate-200` |
| Scattering action buttons above/below tables | Group page actions into a unified `border-b border-slate-200` Command Bar |
| Creating duplicate UI primitives inside `features/` | Reuse or extend primitives in `src/components/ui/` (`Button`, `Input`, `Modal`, `StatusBadge`, `ErrorBanner`) |

## 5. Testing & Narrow Verification Commands
- Use **Vitest** + **React Testing Library**; test user-visible behavior (roles, labels, error banners, API states), not internal implementation details.
- **Commands (Windows PowerShell, offline-capable):**
  - Full frontend verification & build: `.\mvnw.cmd -B -o -pl frontend package`
  - Typecheck: `npm --prefix frontend run typecheck`
  - Lint: `npm --prefix frontend run lint`
  - All tests: `npm --prefix frontend run test`
  - Single test file: `npm --prefix frontend run test -- src/features/audit/__tests__/AuditEventsTable.test.tsx`
