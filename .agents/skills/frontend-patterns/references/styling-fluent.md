# Frontend UI System (Microsoft Fluent 2 + Tailwind CSS v4)

> Production uses **Fluent 2 (`@fluentui/react-components` v9 + `@fluentui/react-icons`) + Tailwind CSS v4**. Check `src/ui-playground/` (DEV route `/ui-playground`) before building or refactoring views.

## 1. Coexistence Mandate
- **Role split:** Tailwind v4 (`src/index.css` `@theme` tokens mapped to Fluent 2 `webLightTheme`) handles layout, grids, breakpoints, spacing, `tabular-nums`, and `1px` hairlines (`border-stroke`, `divide-y`, `divide-x`). Fluent 2 + Griffel (`<FluentProvider theme={webLightTheme}>` in `src/App.tsx`) handles controls, icons, badges, spinners, tabs, and overlays.
- **Zero raw controls / palette leaks:** No raw `<input>`, `<select>`, `<textarea>`, `<button>` action controls, manual `animate-spin` divs, legacy `@fluentui/react` v8, or raw Tailwind colors (`slate-*`, `blue-*`, `red-*`, `amber-*`, `emerald-*`, `text-white`) in `features/` or `routes/`.
- **Flat, anti-card layout:** Use surface hierarchy and `1px` hairlines — never wrap tables, forms, KPIs, or lists in floating rounded cards.

## 2. Forbidden vs. Required
| Element | BANNED | REQUIRED |
|---|---|---|
| **Containers** | `shadow-sm/md/lg/xl/2xl`, `rounded-xl/2xl/3xl`, gradients | `bg-surface` / `bg-canvas` + `1px` `border-stroke` |
| **Status Banners** | Custom `.alert` / `bg-red-50` divs | `<StatusBanner>` / `<ErrorBanner>` (Fluent `<MessageBar>`) |
| **Modals** | Hand-rolled `fixed inset-0` overlays | `components/ui/Modal.tsx` (Fluent `<Dialog>`) |
| **Radius** | `rounded-lg/xl`, `rounded-full` (except avatars/dots) | `rounded` (controls/nav), `rounded-md` max (`DialogSurface`), `rounded-none` (tables/bars) |
| **Separation** | Nested cards, boxed checkboxes on gray bg | `border-b`, `divide-y divide-stroke`; hairline rows + `border-l-2 border-brand` |
| **KPIs** | Separate boxed cards with pastel icon circles | Single flat horizontal strip with `divide-x divide-stroke` |
| **Tabs** | Pill tabs or manual `<button>` tabs | Fluent `<TabList>` + `<Tab>` |
| **Tags / Status** | Colored `<Badge>` pills for every metadata field | `<Tag size="extra-small" appearance="outline">` for metadata; `<StatusBadge>` / dot+text for status only |
| **Data Tables** | Outer card, `even:bg-*`, `UPPERCASE` headers | Fluent `<Table size="small">`, Sentence-case `<TableHeaderCell>`, `border-b border-stroke`, `hover:bg-surface-subtle` |

## 3. Tokens, Elevation & Layout SSOT
- **Colors & surfaces:** See `frontend/src/index.css` (do not duplicate hex codes). Use semantic tokens only: `canvas`, `surface`, `surface-subtle`, `stroke`, `stroke-strong`, `ink`, `ink-secondary`, `ink-muted`, `brand`, `brand-hover`, `brand-tint`, `status-{danger,warning,success,info}-{bg,border,fg}`.
- **Elevation:** No `shadow-*` on static blocks; `tokens.shadow28` / `shadow-md` on floating overlays only (`Modal`, dropdowns, tooltips).
- **Layout primitives (reuse existing files):**
  - App shell & left rail: `frontend/src/routes/AppLayout.tsx`
  - Command bar / page header: `frontend/src/components/ui/`
  - Dense tables: `<div className="w-full max-w-full overflow-x-auto pb-1">` + `useFlatTableStyles` (`src/components/ui/flatTableStyles.ts` overrides Fluent's `table-layout: fixed`), `tabular-nums text-right` for numbers/money/rates/timestamps, `hidden md:table-cell` for secondary columns.
  - Forms: `grid-cols-1 md:grid-cols-2 gap-x-8 gap-y-4` on `bg-surface` using Fluent `<Input>` / `<FluentSelect>` / `<Checkbox>` with preserved a11y semantics (`<label htmlFor>`, `role="alert"`, `aria-invalid`, `role="status"`, `role="tab"`).
