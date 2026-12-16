export type PlaygroundCategory = 'design-system' | 'layouts' | 'pages';

export interface PlaygroundEntry {
  id: string;
  category: PlaygroundCategory;
  title: string;
  summary: string;
  ruleRefs: readonly string[];
}

export const PLAYGROUND_CATEGORIES: ReadonlyArray<{
  id: PlaygroundCategory;
  label: string;
  description: string;
}> = [
  {
    id: 'design-system',
    label: 'Design System',
    description: 'Tokens, 1px hairlines, anti-pattern comparison, and Fluent 2 controls.',
  },
  {
    id: 'layouts',
    label: 'Layouts',
    description: 'App Shell, Split-Pane Master-Detail, and CommandBar + Pivot + KPI Strip.',
  },
  {
    id: 'pages',
    label: 'Pages',
    description: 'End-to-end Treasury FX reference views ready for production cloning.',
  },
];

export const PLAYGROUND_ENTRIES: readonly PlaygroundEntry[] = [
  {
    id: 'tokens-hairlines',
    category: 'design-system',
    title: 'Tokens, Hairlines & Tabular Nums',
    summary: 'Slate surface hierarchy, 1px border-slate-200 dividers, WCAG AA brand tokens, and numeric alignment.',
    ruleRefs: ['styling-fluent.md §2–§3', 'frontend/AGENTS.md §3'],
  },
  {
    id: 'card-soup-comparison',
    category: 'design-system',
    title: 'Anti-Pattern vs. Fluent Minimalist',
    summary: 'Side-by-side comparison eliminating card soup, drop shadows, rounded-xl wrappers, and zebra rows.',
    ruleRefs: ['styling-fluent.md §1–§2'],
  },
  {
    id: 'fluent-primitives',
    category: 'design-system',
    title: 'Fluent 2 Controls & Existing UI',
    summary: 'Coexistence of @fluentui/react-components v9 (makeStyles + overlays) with TFX Tailwind primitives.',
    ruleRefs: ['styling-fluent.md §3', 'frontend/AGENTS.md §2–§3'],
  },
  {
    id: 'workspace-shell',
    category: 'layouts',
    title: 'Workspace App Shell',
    summary: 'h-12 Header + w-60 bg-slate-50 Left Rail with border-l-2 border-blue-700 active indicator.',
    ruleRefs: ['styling-fluent.md §4', 'src/routes/AppLayout.tsx'],
  },
  {
    id: 'split-pane-master-detail',
    category: 'layouts',
    title: 'Split-Pane Master-Detail',
    summary: 'Full-bleed 2-pane workspace separated by 1px divide-x hairline with responsive detail inspector.',
    ruleRefs: ['styling-fluent.md §2 & §4'],
  },
  {
    id: 'data-filter-toolbar',
    category: 'layouts',
    title: 'CommandBar, Pivot Tabs & KPI Strip',
    summary: 'PageHeader + CommandBar + Fluent underline Pivot tabs + 4-column divide-x KPI strip.',
    ruleRefs: ['styling-fluent.md §2 & §4', 'components/ui/CommandBar.tsx'],
  },
  {
    id: 'fx-spot-blotter',
    category: 'pages',
    title: 'FX Spot Deal Blotter',
    summary: 'High-density FX blotter with CommandBar filters, tabular-nums rates/amounts, and row Menu overlay.',
    ruleRefs: ['styling-fluent.md §4', 'lib/formatMoney.ts', 'lib/formatUtcDate.ts'],
  },
  {
    id: 'deal-capture-inspector',
    category: 'pages',
    title: 'FX Deal Capture & Inspector Drawer',
    summary: '2-column flat form on white canvas with Fluent OverlayDrawer for 4-Eyes / Pre-Trade Limit inspection.',
    ruleRefs: ['styling-fluent.md §4', 'ADR-0003', 'ADR-0004'],
  },
  {
    id: 'async-states',
    category: 'pages',
    title: 'Async States (Loading / Empty / Error / Success)',
    summary: 'Canonical RFC 7807 ErrorBanner, flat loading skeleton, hairline empty state, and confirmation banner.',
    ruleRefs: ['api-error-security.md §2–§3', 'components/ui/ErrorBanner.tsx'],
  },
];

export function getDefaultEntryId(): string {
  return PLAYGROUND_ENTRIES[0]?.id ?? 'tokens-hairlines';
}
