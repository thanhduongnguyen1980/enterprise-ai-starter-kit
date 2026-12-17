# Frontend Architecture, Feature Boundaries & Component Design

## 1. Standard Folder Layout
```text
frontend/src/
├── api/
│   ├── generated/      # AUTO-GENERATED from OpenAPI. NEVER hand-edit!
│   └── client.ts       # Shared HTTP wrapper (RAM JWT, credentials:include, W3C traceparent, single-flight 401 refresh, RFC 7807 parser)
├── components/
│   └── ui/             # Fluent 2 (@fluentui/react-components) + Tailwind v4 presentational primitives ONLY (Button, Input, Modal, StatusBadge, StatusBanner, ErrorBanner, CommandBar, PageHeader, ErrorBoundary)
├── features/
│   └── <feature>/      # Vertical business capability (types.ts, api/, components/, __tests__/)
├── lib/                # Pure utilities (formatMoney, formatUtcDate, problemDetailMapper)
├── routes/             # App Shell & routing (AppLayout, AppRoutes, ProtectedRoute, RouterContext)
└── ui-playground/      # DEV-only Fluent 2 + Tailwind v4 living reference (/ui-playground; tree-shaken in prod)
```

## 2. Server State vs. UI State & Component Sizing
- Keep API fetching and reload state inside `features/<feature>/api/use*.ts` custom hooks.
- Keep modal/page containers thin by splitting distinct tabs or workflows into focused child components. Avoid God components with `> 10` `useState` hooks.
- Use `useAuth().hasAuthority(...)` for UI authority gates and `clearSession(...)` when a session is already revoked server-side (avoid redundant logout calls).

## 3. Correct vs. Wrong Code Organization Examples
- **Feature Ownership**
  - **Correct:** Put a domain's API client, custom hooks, and display components in `src/features/<domain>/` and embed its exported component inside another feature when needed.
  - **Wrong:** Defining another domain's endpoints and table markup inside an unrelated feature's `api/` and modal files.
- **App Shell vs. Routing**
  - **Correct:** Keep header/navigation/sign-out chrome in `src/routes/AppLayout.tsx` and route matching in `src/routes/AppRoutes.tsx`.
  - **Wrong:** Mixing navigation chrome, route switching, and feature-specific state inside one file.
- **Shared UI vs. Feature UI**
  - **Correct:** Put generic Fluent 2 wrappers (`Modal`, `StatusBadge`, `Button`, `Input`) in `src/components/ui/`; use `@fluentui/react-components` (`Checkbox`, `Select`, `Spinner`, `TabList`) + `@fluentui/react-icons` inside focused domain components in `src/features/<feature>/components/`.
  - **Wrong:** Writing raw HTML `<input>`/`<select>` or custom CSS spinners inside `features/`, or putting domain-specific selectors inside `src/components/ui/`.
