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
| Wrapping sections/KPIs in `shadow-*` + `rounded-xl` cards (Tailwind utility pattern) | Use flat `bg-white border border-neutral-200` panels subdivided by `divide-y` / `divide-x divide-neutral-200` (design tokens from `tailwind.config.ts` + Fluent 2 Griffel) |
| Scattering action buttons above/below tables | Group page actions into a unified `border-b border-neutral-200` Command Bar |
| Creating duplicate UI primitives inside `features/` | Reuse or extend primitives in `src/components/ui/` |

> **Note on `slate-*` vs `neutral-*` contradiction (resolved 2026-12-19):** Previous guidance used `slate-200` for borders and `shadow-*` utilities. Current standard aligns with Fluent 2 Griffel design tokens (`neutral-*` palette) and avoids utility-only shadows in favor of explicit `border` + `divide` composition. Update legacy references when touched.
