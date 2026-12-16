import { PageHeader } from '../../components/ui/PageHeader';
import { StatusBadge } from '../../components/ui/StatusBadge';
import { formatMoneyString } from '../../lib/formatMoney';
import { formatUtcDateTime } from '../../lib/formatUtcDate';

const SURFACE_TOKENS = [
  { token: 'bg-white', role: 'Primary Canvas & Static Tables', hex: '#FFFFFF', previewClass: 'bg-white' },
  { token: 'bg-slate-50', role: 'Secondary Shell / Left Rail / Row Hover', hex: '#F8FAFC', previewClass: 'bg-slate-50' },
  { token: 'border-slate-200', role: '1px Hairline Section & Row Dividers', hex: '#E2E8F0', previewClass: 'bg-slate-200' },
  { token: 'border-slate-300', role: 'Form Input & Secondary Button Borders', hex: '#CBD5E1', previewClass: 'bg-slate-300' },
  { token: 'bg-blue-700', role: 'Primary Brand / Active Pivot / Focus Ring', hex: '#1D4ED8', previewClass: 'bg-blue-700' },
] as const;

const NUMERIC_SAMPLES = [
  { pair: 'USD/VND', rate: '25415.00', notional: '1250000.00', ccy: 'USD', utc: '2026-12-17T03:15:42Z' },
  { pair: 'EUR/USD', rate: '1.0842', notional: '850000.00', ccy: 'EUR', utc: '2026-12-17T03:18:09Z' },
  { pair: 'JPY/VND', rate: '164.85', notional: '45000000', ccy: 'JPY', utc: '2026-12-17T03:21:55Z' },
] as const;

export function TokensAndHairlinesView() {
  return (
    <div className="space-y-8">
      <PageHeader
        title="Tokens, 1px Hairlines & Tabular Numbers"
        subtitle="Foundation palette, border discipline, and financial numeric alignment per styling-fluent.md."
        actions={<StatusBadge tone="info">Light Mode Locked</StatusBadge>}
      />

      <section aria-labelledby="tokens-heading">
        <h2
          id="tokens-heading"
          className="mb-4 border-b border-slate-200 pb-2 text-base font-semibold text-slate-900"
        >
          1. Surface, Border &amp; Brand Tokens
        </h2>
        <div className="divide-y divide-slate-200 border-y border-slate-200">
          {SURFACE_TOKENS.map((item) => (
            <div
              key={item.token}
              className="flex flex-col gap-2 py-3 sm:flex-row sm:items-center sm:justify-between"
            >
              <div className="flex items-center gap-3">
                <span
                  aria-hidden="true"
                  className={`h-6 w-10 shrink-0 rounded border border-slate-300 ${item.previewClass}`}
                />
                <div>
                  <code className="font-mono text-xs font-semibold text-slate-900">{item.token}</code>
                  <p className="text-xs text-slate-600">{item.role}</p>
                </div>
              </div>
              <span className="font-mono text-xs tabular-nums text-slate-600">{item.hex}</span>
            </div>
          ))}
        </div>
      </section>

      <section aria-labelledby="radius-heading">
        <h2
          id="radius-heading"
          className="mb-4 border-b border-slate-200 pb-2 text-base font-semibold text-slate-900"
        >
          2. Border Radius &amp; Elevation Policy
        </h2>
        <div className="grid grid-cols-1 divide-y divide-slate-200 border-y border-slate-200 md:grid-cols-3 md:divide-x md:divide-y-0">
          <div className="p-4">
            <div className="text-xs font-semibold uppercase tracking-wider text-slate-600">
              Full-Bleed Regions
            </div>
            <div className="mt-2 flex items-center gap-2">
              <div className="h-8 w-20 rounded-none border border-slate-300 bg-slate-50" />
              <code className="font-mono text-xs text-slate-900">rounded-none (0px)</code>
            </div>
            <p className="mt-2 text-xs text-slate-600">Tables, CommandBars, App Shell rails.</p>
          </div>
          <div className="p-4">
            <div className="text-xs font-semibold uppercase tracking-wider text-slate-600">
              Interactive Controls
            </div>
            <div className="mt-2 flex items-center gap-2">
              <div className="h-8 w-20 rounded border border-slate-300 bg-white" />
              <code className="font-mono text-xs text-slate-900">rounded (4px)</code>
            </div>
            <p className="mt-2 text-xs text-slate-600">Buttons, inputs, selects, status badges.</p>
          </div>
          <div className="p-4">
            <div className="text-xs font-semibold uppercase tracking-wider text-slate-600">
              Floating Overlays Only
            </div>
            <div className="mt-2 flex items-center gap-2">
              <div className="h-8 w-20 rounded-md border border-slate-200 bg-white shadow-md" />
              <code className="font-mono text-xs text-slate-900">rounded-md + shadow-md</code>
            </div>
            <p className="mt-2 text-xs text-slate-600">
              Modal, Dialog, Popover, Menu, Tooltip, Drawer ONLY.
            </p>
          </div>
        </div>
      </section>

      <section aria-labelledby="tabular-heading">
        <h2
          id="tabular-heading"
          className="mb-4 border-b border-slate-200 pb-2 text-base font-semibold text-slate-900"
        >
          3. Financial Typography &amp; <code className="font-mono">tabular-nums</code> Alignment
        </h2>
        <div className="w-full overflow-x-auto">
          <table className="w-full border-collapse text-left">
            <thead>
              <tr className="border-b border-slate-200 bg-white text-xs font-semibold uppercase tracking-wider text-slate-600">
                <th className="py-2 pr-4">Pair</th>
                <th className="px-4 py-2 text-right">Spot Rate</th>
                <th className="px-4 py-2 text-right">Notional (String Precision)</th>
                <th className="hidden py-2 pl-4 text-right md:table-cell">Captured (UTC)</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-200 text-sm text-slate-800">
              {NUMERIC_SAMPLES.map((row) => (
                <tr key={row.pair} className="h-10 transition-colors hover:bg-slate-50">
                  <td className="py-2 pr-4 font-semibold text-slate-900">{row.pair}</td>
                  <td className="px-4 py-2 text-right font-mono tabular-nums text-slate-900">
                    {row.rate}
                  </td>
                  <td className="px-4 py-2 text-right font-mono tabular-nums text-slate-900">
                    {formatMoneyString(row.notional, row.ccy)}
                  </td>
                  <td className="hidden py-2 pl-4 text-right font-mono text-xs tabular-nums text-slate-600 md:table-cell">
                    {formatUtcDateTime(row.utc)}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </div>
  );
}
