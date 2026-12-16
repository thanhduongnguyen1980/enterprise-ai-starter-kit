# Frontend UI Design System & Layout Patterns (Microsoft Fluent 2 + Tailwind CSS v4)

> Production uses **Microsoft Fluent 2 (`@fluentui/react-components` v9 + `@fluentui/react-icons`) + Tailwind CSS v4 (`@tailwindcss/vite`, `@import "tailwindcss";`) Coexistence**. Consult alongside `src/ui-playground/` (DEV route `/ui-playground`) when creating new views, tables, forms, modals, or refactoring layout structure.

## 1. Core Philosophy & Coexistence Mandate (MANDATORY)
- **Role Split:** Use **Tailwind CSS v4** for page layout, grids, responsive breakpoints (`sm:`, `md:`, `lg:`, `xl:`), spacing, `tabular-nums`, and flat `1px` hairlines (`border-slate-200`, `divide-y`, `divide-x`). Use **`@fluentui/react-components` + `@fluentui/react-icons` + Griffel `makeStyles`/`tokens`** (under root `<FluentProvider theme={webLightTheme}>` in `src/App.tsx` and Segoe UI font stack in `src/index.css`) for all interactive UI controls, icons, badges, spinners, tabs, and floating overlays.
- **Zero Raw Form/Action Controls:** Do NOT introduce raw `<input>`, `<select>`, `<textarea>`, `<button>` action controls, or manual Tailwind `animate-spin` divs inside `features/` or `routes/`. Always reuse `src/components/ui/` (`Button`, `Input`, `Modal`, `StatusBadge`, `ErrorBanner`, `CommandBar`, `PageHeader`) or `@fluentui/react-components` (`Checkbox`, `Select`, `TabList`/`Tab`, `Spinner`, `Badge`, `Tooltip`, `Popover`, `Dialog`). Legacy Fluent UI v8 (`@fluentui/react`) is strictly forbidden.
- **Flat & Content-First:** Prioritize typography, alignment, and whitespace over decorative containers.
- **Anti-Card Policy:** Do NOT wrap tables, forms, KPI metrics, or lists inside floating rounded cards. Use `1px` hairline dividers (`border-slate-200`) and subtle surface contrast (`bg-slate-50` vs `bg-white`).

## 2. Forbidden vs. Required Tailwind Classes
| Element | BANNED (Default AI Habits) | REQUIRED (Microsoft Fluent Style) |
|---|---|---|
| **Containers** | `shadow-sm/md/lg/xl/2xl`, `rounded-xl/2xl/3xl`, gradients | Flat surfaces (`bg-white`, `bg-slate-50`) + `1px` borders (`border-slate-200`) |
| **Border Radius** | `rounded-lg/xl`, `rounded-full` (except avatars/dots) | `rounded` (4px) for buttons/inputs/badges; `rounded-md` (6px) max for `Modal` dialogs; `rounded-none` for full-bleed tables/bars |
| **Section Separation** | Nested cards inside gray backgrounds | Horizontal/vertical hairlines (`border-b`, `divide-y divide-slate-200`) |
| **KPI / Metrics** | Separate boxed cards with pastel icon circles | Single flat horizontal summary strip separated by `divide-x divide-slate-200` |
| **Tabs** | Pill tabs (`bg-slate-100 p-1 rounded-lg`) | Fluent Pivot underline tabs (`border-b-2 border-blue-700`) |
| **Data Tables** | Outer card wrapper, zebra striping (`even:bg-slate-50`) | Full-bleed flat table (`w-full overflow-x-auto`), `border-b border-slate-200`, `hover:bg-slate-50` |

## 3. Color System & Elevation
- **Surfaces & Borders:** Primary `bg-white`, Secondary Shell `bg-slate-50`, Hover `hover:bg-slate-100` (controls) / `hover:bg-slate-50` (rows), Hairlines `border-slate-200` (inputs `border-slate-300`).
- **Typography:** Primary `text-slate-900`, Secondary `text-slate-600`, Muted `text-slate-400`.
- **Brand & Semantics (WCAG AA):** Primary `blue-700` (`hover:bg-blue-800`, `focus:border-blue-700 focus:ring-1 focus:ring-blue-700`); Semantic `emerald-*` (success), `amber-*` (warning), `red-*` (danger).
- **Elevation:** `shadow-*` is strictly forbidden on static layout blocks; use `shadow-md` ONLY on floating overlays (`Modal`, dropdowns, tooltips).

## 4. Standard Layout Primitives
- **App Shell (`AppLayout.tsx`):** Header `h-12 bg-white border-b border-slate-200 px-4 flex items-center justify-between`; Left Rail `hidden md:flex w-60 bg-slate-50 border-r border-slate-200` (active item: `bg-slate-200/60 font-semibold text-slate-900 border-l-2 border-blue-700`); Main `flex-1 bg-white px-4 py-5 md:px-8 md:py-6 overflow-y-auto`.
- **Command Bar:** `min-h-10 border-b border-slate-200 flex flex-wrap items-center gap-1.5 px-2 py-1.5 bg-white`.
- **KPI Stat Strip:** `grid grid-cols-2 lg:grid-cols-4 divide-y lg:divide-y-0 lg:divide-x divide-slate-200 border-b border-slate-200 bg-white`.
- **Dense Data Table:** Wrap ONLY in `<div className="w-full overflow-x-auto">`; row `h-10 text-sm text-slate-800 divide-y divide-slate-200`; header `border-b border-slate-200 text-xs font-semibold text-slate-600 uppercase tracking-wider bg-white`; numeric/money/rate/timestamp columns MUST use `tabular-nums text-right`; hide secondary columns on mobile via `hidden md:table-cell`.
- **Forms:** `grid-cols-1 md:grid-cols-2 gap-x-8 gap-y-4` directly on white canvas; section title `text-base font-semibold text-slate-900 pb-2 border-b border-slate-200 mb-4`; inputs `h-8 px-2.5 text-sm bg-white border border-slate-300 rounded text-slate-900 focus:outline-none focus:border-blue-700 focus:ring-1 focus:ring-blue-700`.

## 5. Pre-Output Self-Check
1. Used `src/components/ui/` or `@fluentui/react-components` + `@fluentui/react-icons` (`Checkbox`, `Select`, `Spinner`, `TabList`, `Badge`, `Input`, `Button`, `Modal`) instead of raw HTML `<input>`/`<select>`/`<button>` controls or custom CSS spinners?
2. Preserved accessible semantics (`<label htmlFor>`, `role="alert"`, `aria-invalid`, `role="status"`) compatible with React Testing Library queries?
3. Zero `shadow-*` on static page sections, tables, or metric blocks (floating overlays / `Modal` `tokens.shadow28` only)?
4. Zero `rounded-xl` / `rounded-2xl` / `even:bg-` classes?
5. Sections separated by whitespace and `1px` `border-slate-200` hairlines instead of nested cards?
6. Numeric/monetary/timestamp columns use `tabular-nums text-right` and layouts stay responsive (`grid-cols-1` -> `md:` / `lg:`)?
7. Checked against the matching `/design-system`, `/layouts`, or `/pages` reference in `src/ui-playground/` (`/ui-playground` in DEV)?
