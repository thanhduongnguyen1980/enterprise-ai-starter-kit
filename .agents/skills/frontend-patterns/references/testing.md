# Frontend Testing & Do/Don't Reference

## 1. Vitest + React Testing Library Rules
- Use **Vitest** (`vi.fn()`, `vi.spyOn()`) per `frontend/vite.config.ts` — never Jest APIs (`jest.fn()`).
- Test user-visible behavior (ARIA roles, labels, error banners, loading/empty/success states), not internal implementation details.
- Use synthetic test data only; zero real PII or tokens in fixtures.

## 2. Do / Don't Quick Reference
| Avoid (Don't) | Do Instead |
|---|---|
| Editing files under `src/api/generated/` | Update approved OpenAPI YAML -> regenerate via `.\mvnw.cmd -pl frontend validate -Popenapi` |
| Using `jest.fn()` or Jest matchers | Use **Vitest** (`vi.fn()`, `vi.spyOn()`) per `vite.config.ts` |
| Unvalidated casts (`e.target.value as UserStatus`) | Validate with a runtime allowlist parser |
| Currency arithmetic in JS floats (`0.1 + 0.2`) | Keep strings in inputs; perform financial calculations server-side |
| Swallowing API/network errors silently | Use `toProblemDetail(...)` + `<ErrorBanner>` showing `errorCode` and `traceId` |
| Installing a new npm package for simple UI/state | Reuse `components/ui/`, `@fluentui/react-components`, custom hooks, or native browser APIs first |
| Using raw HTML `<input>`, `<select>`, or CSS spin divs in views | Use `src/components/ui/` wrappers or `@fluentui/react-components` (`Checkbox`, `Select`, `Spinner`, `TabList`) + `@fluentui/react-icons` with accessible labels/roles |
| Wrapping sections/KPIs in `shadow-*` + `rounded-xl` cards (Tailwind utility pattern) | Use flat `bg-surface border border-stroke` panels subdivided by `divide-y` / `divide-x divide-stroke` (Tailwind v4 `@theme` semantic tokens in `src/index.css` mapped to Fluent 2 CSS vars) |
| Scattering action buttons above/below tables | Group page actions into a unified `border-b border-stroke` Command Bar |
| Creating duplicate UI primitives inside `features/` | Reuse or extend primitives in `src/components/ui/` |

> **Note on design tokens (resolved 2026-12-19):** Production uses **Fluent 2 + Tailwind CSS v4 Coexistence** with `@theme` semantic tokens in `src/index.css` (`canvas`, `surface`, `surface-subtle`, `stroke`, `ink`, `brand`, `status-*`). Do NOT use raw Tailwind palette classes (`slate-*`, `neutral-*`, `blue-*`, `red-*`, `amber-*`, `emerald-*`) or reference a legacy `tailwind.config.ts`.
