# Frontend UI Design System & Layout Patterns (Microsoft Fluent 2 + Tailwind CSS v4)

> Production uses **Microsoft Fluent 2 (`@fluentui/react-components` v9 + `@fluentui/react-icons`) + Tailwind CSS v4 (`@tailwindcss/vite`, `@import "tailwindcss";`) Coexistence**. Consult alongside `src/ui-playground/` (DEV route `/ui-playground`) when creating new views, tables, forms, modals, or refactoring layout structure.

## 1. Core Philosophy & Coexistence Mandate (MANDATORY)
- **Role Split:** Use **Tailwind CSS v4** (`@theme` semantic tokens in `src/index.css` bridged to Fluent 2 `webLightTheme` CSS vars) for page layout, grids, responsive breakpoints (`sm:`, `md:`, `lg:`, `xl:`), spacing, `tabular-nums`, and flat `1px` hairlines (`border-stroke`, `divide-y`, `divide-x`). Use **`@fluentui/react-components` + `@fluentui/react-icons` + Griffel `makeStyles`/`tokens`** (under root `<FluentProvider theme={webLightTheme}>` in `src/App.tsx` and Segoe UI font stack in `src/index.css`) for all interactive UI controls, icons, badges, spinners, tabs, and floating overlays.
- **Zero Raw Form Controls or Bootstrap Colors:** Do NOT introduce raw `<input>`, `<select>`, `<textarea>`, `<button>` action controls, manual `animate-spin` divs, OR direct Tailwind saturated palette colors (`slate-*`, `blue-*`, `red-*`, `amber-*`, `emerald-*`) inside `features/` or `routes/`. Always use `src/index.css` semantic tokens (`canvas`, `surface`, `surface-subtle`, `stroke`, `ink`, `brand`, `status-*`), `<StatusBanner>`, `src/components/ui/`, and `@fluentui/react-components`. Legacy Fluent UI v8 (`@fluentui/react`) is strictly forbidden.
- **Flat & Content-First:** Prioritize typography, alignment, and whitespace over decorative containers.
- **Anti-Card Policy:** Do NOT wrap tables, forms, KPI metrics, or lists inside floating rounded cards. Use `1px` hairline dividers (`border-stroke`) and surface hierarchy (`bg-canvas` `#f5f5f5` -> `bg-surface` `#ffffff` -> `bg-surface-subtle` `#fafafa`).

## 2. Forbidden vs. Required Tailwind Classes
| Element | BANNED (Default AI Habits) | REQUIRED (Microsoft Fluent Style) |
|---|---|---|
| **Containers** | `shadow-sm/md/lg/xl/2xl`, `rounded-xl/2xl/3xl`, gradients | Flat surfaces (`bg-surface`, `bg-canvas`) + `1px` borders (`border-stroke`) |
| **Status Banners** | Bootstrap `.alert` boxes (`bg-red-50`, custom bordered divs) | Fluent `<MessageBar>` via `<StatusBanner>` / `<ErrorBanner>` (`intent="info\|warning\|success\|error"`) |
| **Modals / Dialogs** | Hand-rolled `<div className="fixed inset-0 ...">` overlay boxes | Fluent `<Dialog>` / `<DialogSurface>` via `components/ui/Modal.tsx` |
| **Border Radius** | `rounded-lg/xl`, `rounded-full` (except avatars/dots) | `rounded` (4px) for controls/nav items; `rounded-md` (6px) max for `DialogSurface`; `rounded-none` for full-bleed tables/bars |
| **Section Separation** | Nested cards or boxed checkboxes inside gray backgrounds | Horizontal/vertical hairlines (`border-b`, `divide-y divide-stroke`); selector/permission lists use flat hairline rows + `border-l-2 border-brand` |
| **KPI / Metrics** | Separate boxed cards with pastel icon circles | Single flat horizontal summary strip separated by `divide-x divide-stroke` |
| **Tabs** | Pill tabs (`bg-slate-100 p-1 rounded-lg`) or manual `<button>` tabs | Fluent `<TabList>` + `<Tab>` |
| **Tags vs Statuses** | Wrapping every role/desk/authority in colored `<Badge>` pills | `<Tag size="extra-small" appearance="outline">` for metadata tags; `<StatusBadge>` or status dot + text ONLY for status states |
| **Data Tables** | Outer card wrapper, zebra striping (`even:bg-*`), `UPPERCASE` headers | Fluent `<Table size="small">` (`w-full overflow-x-auto`), Sentence-case `<TableHeaderCell>`, `border-b border-stroke`, `hover:bg-surface-subtle` |

## 3. Semantic Color System & 3-Layer Surface Hierarchy (`src/index.css`)
- **3-Layer Surfaces (Pure Fluent Neutral):** Layer 0 Shell/Canvas `bg-canvas` (`#f5f5f5` / `--colorNeutralBackground3`), Layer 1 Primary Workspace `bg-surface` (`#ffffff` / `--colorNeutralBackground1`), Layer 2 Subtle/Header `bg-surface-subtle` (`#fafafa` / `--colorNeutralBackground2`).
- **Strokes & Ink:** Hairlines `border-stroke` (`#e0e0e0`), Control strokes `border-stroke-strong` (`#d1d1d1`); Text `text-ink` (`#242424`), `text-ink-secondary` (`#424242`), `text-ink-muted` (`#616161`).
- **Brand & MessageBar Statuses:** Microsoft Brand `brand` (`#0f6cbd`), hover `brand-hover` (`#115ea3`), tint `brand-tint` (`#ebf3fc`); Statuses use `status-{danger,warning,success,info}-{bg,border,fg}` via `<StatusBanner>` and `<ErrorBanner>`.
- **Elevation:** `shadow-*` is strictly forbidden on static layout blocks; use `tokens.shadow28` / `shadow-md` ONLY on floating overlays (`Modal`, dropdowns, tooltips).

## 4. Standard Layout Primitives
- **App Shell (`AppLayout.tsx`):** Header `h-12 bg-canvas border-b border-stroke px-4 flex items-center justify-between`; Left Rail `hidden md:flex w-60 bg-canvas border-r border-stroke` (active item: `bg-surface font-semibold text-ink border-l-2 border-brand`); Main `flex-1 bg-surface px-4 py-5 md:px-8 md:py-6 overflow-y-auto`.
- **Command Bar:** `min-h-10 border-b border-stroke flex flex-wrap items-center gap-1.5 px-2 py-1.5 bg-surface`.
- **KPI Stat Strip:** `grid grid-cols-2 lg:grid-cols-4 divide-y lg:divide-y-0 lg:divide-x divide-stroke border-b border-stroke bg-surface`.
- **Dense Data Table:** Wrap in `<div className="w-full max-w-full overflow-x-auto pb-1">` and apply `useFlatTableStyles` (`src/components/ui/flatTableStyles.ts`: Griffel `tableLayout: 'auto'` + explicit `minWidth` overriding Fluent `<Table>`'s default `table-layout: fixed` to prevent portrait mobile column overlap); use Sentence-case `<TableHeaderCell>`, `tabular-nums text-right` on numeric/money/rate/timestamp columns, and `hidden md:table-cell` for secondary columns.
- **Forms:** `grid-cols-1 md:grid-cols-2 gap-x-8 gap-y-4` on `bg-surface`; section title `text-base font-semibold text-ink pb-2 border-b border-stroke mb-4`; use `<Input>` / `<FluentSelect>` / `<Checkbox>` from `components/ui/` and `@fluentui/react-components`.

## 5. Pre-Output Self-Check
1. Zero direct `slate-*`, `blue-*`, `red-*`, `amber-*`, `emerald-*`, or `text-white` classes — used `src/index.css` semantic tokens (`canvas`, `surface`, `stroke`, `ink`, `brand`, `status-*`)?
2. Used `<MessageBar>` (via `<StatusBanner>` / `<ErrorBanner>`) and `<Dialog>` (via `<Modal>`) instead of Bootstrap-style custom alert/modal boxes?
3. Used `<Table>`, `<TabList>`/`<Tab>`, `<Tag>`, `<Checkbox>`, `<Select>`, `<Spinner>`, `<Input>`, `<Button>` instead of raw HTML controls or boxed checkbox grids?
4. Preserved accessible semantics (`<label htmlFor>`, `role="alert"`, `aria-invalid`, `role="status"`, `role="tab"`) compatible with React Testing Library queries?
5. Zero `shadow-*` on static blocks, zero `rounded-xl`/`rounded-2xl`/`even:bg-`/uppercase table headers, `tabular-nums text-right` on numbers/timestamps, and checked against `/ui-playground`?
