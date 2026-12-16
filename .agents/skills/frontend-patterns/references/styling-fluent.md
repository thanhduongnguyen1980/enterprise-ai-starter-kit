# Frontend UI Design System & Layout Patterns (Microsoft Fluent Minimalist)

> Configured natively via `@tailwindcss/vite` and `src/index.css` (`@import "tailwindcss";`, no `tailwind.config.js`). Consult alongside `src/ui-playground/` (DEV route `/ui-playground`) when creating new views, tables, forms, or refactoring layout structure.

## 1. Core Philosophy
- **Flat & Content-First:** Prioritize typography, alignment, and whitespace over decorative containers.
- **Anti-Card Policy:** Do NOT wrap tables, forms, KPI metrics, or lists inside floating rounded cards. Use `1px` hairline dividers (`border-slate-200`) and subtle surface contrast (`bg-slate-50` vs `bg-white`).
- **Responsive Utility:** Keep mobile-first Tailwind prefixes (`sm:`, `md:`, `lg:`, `xl:`) for grids, padding, table column visibility, and drawer collapsing.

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
1. Zero `shadow-*` on static page sections, tables, or metric blocks (floating overlays only)?
2. Zero `rounded-xl` / `rounded-2xl` classes?
3. Sections separated by whitespace and `1px` `border-slate-200` hairlines instead of nested cards?
4. Numeric/monetary columns use `tabular-nums text-right` with no zebra striping?
5. Responsive across mobile (`grid-cols-1`) and desktop (`md:` / `lg:`)?
6. Checked against the matching `/design-system`, `/layouts`, or `/pages` reference in `src/ui-playground/` (`/ui-playground` in DEV)?
