import { PageHeader } from '../../components/ui/PageHeader';
import { StatusBadge } from '../../components/ui/StatusBadge';
import { StatusBanner } from '../../components/ui/StatusBanner';
import { formatMoneyString } from '../../lib/formatMoney';
import { formatUtcDateTime } from '../../lib/formatUtcDate';

const SURFACE_TOKENS = [
  { token: 'bg-surface', role: 'Layer 1 Primary Workspace & Tables', hex: '#FFFFFF', previewClass: 'bg-surface' },
  { token: 'bg-canvas', role: 'Layer 0 App Shell, Left Rail & Login Canvas', hex: '#F5F5F5', previewClass: 'bg-canvas' },
  { token: 'bg-surface-subtle', role: 'Layer 2 Subtle Header & Strip Contrast', hex: '#FAFAFA', previewClass: 'bg-surface-subtle' },
  { token: 'border-stroke', role: '1px Hairline Section & Row Dividers', hex: '#E0E0E0', previewClass: 'bg-stroke' },
  { token: 'border-stroke-strong', role: 'Control & Secondary Input Borders', hex: '#D1D1D1', previewClass: 'bg-stroke-strong' },
  { token: 'bg-brand', role: 'Microsoft Brand Accent / Active Indicator', hex: '#0F6CBD', previewClass: 'bg-brand' },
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
        title="Semantic Tokens, Surface Hierarchy & Tabular Numbers"
        subtitle="Fluent 2 webLightTheme variables bridged to Tailwind v4 @theme — zero Bootstrap-style saturated colors."
        actions={<StatusBadge tone="info">Fluent 2 Tokens Active</StatusBadge>}
      />

      <section aria-labelledby="tokens-heading">
        <h2
          id="tokens-heading"
          className="mb-4 border-b border-stroke pb-2 text-base font-semibold text-ink"
        >
          1. Surface, Stroke &amp; Brand Semantic Tokens
        </h2>
        <div className="divide-y divide-stroke border-y border-stroke">
          {SURFACE_TOKENS.map((item) => (
            <div
              key={item.token}
              className="flex flex-col gap-2 py-3 sm:flex-row sm:items-center sm:justify-between"
            >
              <div className="flex items-center gap-3">
                <span
                  aria-hidden="true"
                  className={`h-6 w-10 shrink-0 rounded border border-stroke-strong ${item.previewClass}`}
                />
                <div>
                  <code className="font-mono text-xs font-semibold text-ink">{item.token}</code>
                  <p className="text-xs text-ink-muted">{item.role}</p>
                </div>
              </div>
              <span className="font-mono text-xs tabular-nums text-ink-muted">{item.hex}</span>
            </div>
          ))}
        </div>
      </section>

      <section aria-labelledby="messagebar-heading" className="space-y-3">
        <h2
          id="messagebar-heading"
          className="mb-2 border-b border-stroke pb-2 text-base font-semibold text-ink"
        >
          2. Fluent 2 MessageBar Status Hierarchy (<code className="font-mono">StatusBanner</code>)
        </h2>
        <div className="grid gap-3 md:grid-cols-2">
          <StatusBanner tone="info">
            <span className="font-semibold">Info:</span> Whisper-quiet tint + semantic icon + neutral ink.
          </StatusBanner>
          <StatusBanner tone="success">
            <span className="font-semibold">Success:</span> Role permissions updated cleanly.
          </StatusBanner>
          <StatusBanner tone="warning">
            <span className="font-semibold">Warning:</span> Saving revokes active user sessions.
          </StatusBanner>
          <StatusBanner tone="danger" role="alert">
            <span className="font-semibold">Danger:</span> Role SoD violation detected.
          </StatusBanner>
        </div>
      </section>

      <section aria-labelledby="radius-heading">
        <h2
          id="radius-heading"
          className="mb-4 border-b border-stroke pb-2 text-base font-semibold text-ink"
        >
          3. Border Radius &amp; Elevation Policy
        </h2>
        <div className="grid grid-cols-1 divide-y divide-stroke border-y border-stroke md:grid-cols-3 md:divide-x md:divide-y-0">
          <div className="p-4">
            <div className="text-xs font-semibold uppercase tracking-wider text-ink-muted">
              Full-Bleed Regions
            </div>
            <div className="mt-2 flex items-center gap-2">
              <div className="h-8 w-20 rounded-none border border-stroke-strong bg-canvas" />
              <code className="font-mono text-xs text-ink">rounded-none (0px)</code>
            </div>
            <p className="mt-2 text-xs text-ink-muted">Tables, CommandBars, App Shell rails.</p>
          </div>
          <div className="p-4">
            <div className="text-xs font-semibold uppercase tracking-wider text-ink-muted">
              Interactive Controls
            </div>
            <div className="mt-2 flex items-center gap-2">
              <div className="h-8 w-20 rounded border border-stroke-strong bg-surface" />
              <code className="font-mono text-xs text-ink">rounded (4px)</code>
            </div>
            <p className="mt-2 text-xs text-ink-muted">Buttons, inputs, selects, status badges.</p>
          </div>
          <div className="p-4">
            <div className="text-xs font-semibold uppercase tracking-wider text-ink-muted">
              Floating Overlays Only
            </div>
            <div className="mt-2 flex items-center gap-2">
              <div className="h-8 w-20 rounded-md border border-stroke bg-surface shadow-md" />
              <code className="font-mono text-xs text-ink">rounded-md + shadow-md</code>
            </div>
            <p className="mt-2 text-xs text-ink-muted">
              Modal, Dialog, Popover, Menu, Tooltip, Drawer ONLY.
            </p>
          </div>
        </div>
      </section>

      <section aria-labelledby="tabular-heading">
        <h2
          id="tabular-heading"
          className="mb-4 border-b border-stroke pb-2 text-base font-semibold text-ink"
        >
          4. Financial Typography &amp; <code className="font-mono">tabular-nums</code> Alignment
        </h2>
        <div className="w-full overflow-x-auto">
          <table className="w-full border-collapse text-left">
            <thead>
              <tr className="border-b border-stroke bg-surface text-xs font-semibold text-ink-secondary">
                <th className="py-2 pr-4">Pair</th>
                <th className="px-4 py-2 text-right">Spot Rate</th>
                <th className="px-4 py-2 text-right">Notional (String Precision)</th>
                <th className="hidden py-2 pl-4 text-right md:table-cell">Captured (UTC)</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-stroke text-sm text-ink-secondary">
              {NUMERIC_SAMPLES.map((row) => (
                <tr key={row.pair} className="h-10 transition-colors hover:bg-surface-subtle">
                  <td className="py-2 pr-4 font-semibold text-ink">{row.pair}</td>
                  <td className="px-4 py-2 text-right font-mono tabular-nums text-ink">
                    {row.rate}
                  </td>
                  <td className="px-4 py-2 text-right font-mono tabular-nums text-ink">
                    {formatMoneyString(row.notional, row.ccy)}
                  </td>
                  <td className="hidden py-2 pl-4 text-right font-mono text-xs tabular-nums text-ink-muted md:table-cell">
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
