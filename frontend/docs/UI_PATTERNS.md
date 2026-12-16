# Frontend UI Design System & Layout Patterns (Microsoft Fluent Minimalist)

> **Tier 3 Reference** — Consult ONLY when creating new views, tables, forms, or refactoring layout structure.

## 1. Core Philosophy
Follow **Microsoft Fluent 2 / Microsoft 365 / Azure Portal** design principles:
- **Flat & Content-First:** Prioritize typography, alignment, and whitespace over decorative containers.
- **Anti-Card Policy:** Do NOT wrap tables, forms, KPI metrics, or lists inside floating rounded cards. Use `1px` hairline dividers (`border-slate-200`) and subtle surface contrast (`bg-slate-50` vs `bg-white`) instead.
- **Responsive Utility:** Keep Tailwind responsive prefixes (`sm:`, `md:`, `lg:`, `xl:`) for grid columns, padding, table column visibility, and drawer collapsing while keeping visual styling flat.

## 2. Forbidden vs. Required Tailwind Classes

| Element | BANNED (Default AI Habits) | REQUIRED (Microsoft Fluent Style) |
| :--- | :--- | :--- |
| **Containers** | `shadow-sm`, `shadow-md`, `shadow-lg`, `rounded-xl`, `rounded-2xl` | Flat surfaces (`bg-white`, `bg-slate-50`) + `1px` borders (`border-slate-200`) |
| **Border Radius** | `rounded-lg`, `rounded-xl`, `rounded-full` (except avatars/status dots) | `rounded` (`4px`) for buttons/inputs; `rounded-md` (`6px`) max for `Modal` dialogs |
| **Section Separation** | Nested cards inside gray backgrounds ("Card-ception") | Horizontal/vertical hairlines (`border-b`, `divide-y divide-slate-200`) |
| **KPI / Metrics** | Separate boxed cards with colorful pastel icon circles | Single flat horizontal summary strip separated by `divide-x divide-slate-200` |
| **Tabs** | Pill tabs (`bg-slate-100 p-1 rounded-lg`) | Fluent Pivot underline tabs (`border-b-2 border-blue-700`) |
| **Data Tables** | Outer bordered/rounded card wrapper, zebra striping (`even:bg-slate-50`) | Full-bleed flat table (`w-full overflow-x-auto`), `border-b border-slate-200`, `hover:bg-slate-50` |

## 3. Color System & Elevation (Aligned with `frontend/AGENTS.md`)
- **Canvas & Surfaces:**
  - Primary Workspace: `bg-white`
  - Secondary Shell (Sidebar / Sub-header): `bg-slate-50`
  - Hover State: `hover:bg-slate-100` (controls) / `hover:bg-slate-50` (table rows)
  - Hairline Borders: `border-slate-200` (inputs: `border-slate-300`)
- **Typography Colors:**
  - Primary Text: `text-slate-900`
  - Secondary / Label Text: `text-slate-600`
  - Muted / Placeholder: `text-slate-400`
- **Brand Accent & Semantics:**
  - Primary Action / Active Indicator / Focus Ring: `blue-700` (`hover:bg-blue-800`, `focus:border-blue-700 focus:ring-1 focus:ring-blue-700`).
  - Semantic Status (`StatusBadge` / `ErrorBanner`): `emerald-*` (success), `amber-*` (warning/pending), `red-*` (danger/error).
  - Never use gradients (`bg-gradient-*`) or multi-colored decorative icon backgrounds.
- **Elevation:**
  - `shadow-*` is strictly forbidden on static layout blocks. Only use `shadow-md` on floating overlays (`Modal`, dropdown menus, popovers).

## 4. Standard Microsoft Layout Primitives

### A. App Shell (`src/routes/AppLayout.tsx`)
- **Top Header:** Fixed height `h-12`, `bg-white border-b border-slate-200 px-4 flex items-center justify-between`.
- **Left Navigation Rail:** Collapsible on mobile (`hidden md:flex`), `w-60 bg-slate-50 border-r border-slate-200`. Active item uses `bg-slate-200/60 font-semibold text-slate-900` with a left `2px` accent bar (`border-l-2 border-blue-700`).
- **Main Content Area:** Fluid `flex-1 bg-white px-4 py-5 md:px-8 md:py-6 overflow-y-auto`.

### B. Command Bar (Page Actions)
- Place a flat action toolbar directly above lists/tables instead of floating action buttons:
  - Container: `min-h-10 border-b border-slate-200 flex flex-wrap items-center gap-1.5 px-2 py-1.5 bg-white`
  - Ghost Action Button: `h-8 px-2.5 text-sm text-slate-700 hover:bg-slate-100 rounded inline-flex items-center gap-1.5`
  - Primary Action Button: `h-8 px-3 text-sm font-medium bg-blue-700 text-white hover:bg-blue-800 rounded inline-flex items-center gap-1.5`

### C. KPI Stat Strip
- Single flat horizontal strip: `grid grid-cols-2 lg:grid-cols-4 divide-y lg:divide-y-0 lg:divide-x divide-slate-200 border-b border-slate-200 bg-white`.

### D. Dense Data Table (`DetailsList` Pattern)
- Wrap ONLY in `<div className="w-full overflow-x-auto">` (no outer border or `rounded-*` card wrapper).
- Compact row height (`h-10`) with `text-sm text-slate-800` and `divide-y divide-slate-200`.
- Header row: `border-b border-slate-200 text-xs font-semibold text-slate-600 uppercase tracking-wider bg-white`.
- Numeric, currency, FX rate, and timestamp columns MUST use `tabular-nums text-right`.
- Hide secondary columns on small screens using `hidden md:table-cell`.

### E. Forms & Detail Views
- Use clean 1-column or 2-column responsive grids (`grid-cols-1 md:grid-cols-2 gap-x-8 gap-y-4`) directly on the white canvas.
- Group related form sections with a flat section title (`text-base font-semibold text-slate-900 pb-2 border-b border-slate-200 mb-4`), never a card.
- Inputs / Selects: `h-8 px-2.5 text-sm bg-white border border-slate-300 rounded text-slate-900 focus:outline-none focus:border-blue-700 focus:ring-1 focus:ring-blue-700`.

## 5. Pre-Output Self-Check
Before finalizing any React component, verify:
1. Are there zero `shadow-*` classes on page sections, tables, or metric blocks (allowed only on floating overlays)?
2. Are there zero `rounded-xl` / `rounded-2xl` classes?
3. Are sections separated by whitespace and `1px` `border-slate-200` hairlines rather than nested boxes?
4. Do numeric/monetary columns use `tabular-nums text-right` and avoid zebra striping?
5. Does the layout remain responsive across mobile (`grid-cols-1`) and desktop (`md:` / `lg:`)?