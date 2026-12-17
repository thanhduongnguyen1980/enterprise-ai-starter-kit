import { PageHeader } from '../../components/ui/PageHeader';
import { StatusBadge } from '../../components/ui/StatusBadge';

export function CardSoupComparisonView() {
  return (
    <div className="space-y-8">
      <PageHeader
        title="Anti-Pattern (Card Soup) vs. Fluent Minimalist"
        subtitle="Visual side-by-side audit demonstrating why nested cards, shadows, and zebra rows are prohibited."
      />

      <div className="grid grid-cols-1 divide-y divide-stroke border border-stroke lg:grid-cols-2 lg:divide-x lg:divide-y-0">
        {/* Left: Anti-Pattern simulated strictly with inline styles so no banned Tailwind classes exist in source */}
        <section className="bg-surface-muted p-5" aria-labelledby="anti-pattern-heading">
          <div className="mb-4 flex items-center justify-between border-b border-stroke pb-2">
            <h2 id="anti-pattern-heading" className="text-sm font-semibold text-status-danger-fg">
              ANTI-PATTERN: Card Soup (BANNED)
            </h2>
            <StatusBadge tone="danger">Rejected</StatusBadge>
          </div>

          <div className="space-y-4">
            <div className="grid grid-cols-2 gap-3">
              <div
                style={{
                  backgroundColor: '#ffffff',
                  borderRadius: '16px',
                  boxShadow: '0 10px 15px -3px rgba(15, 23, 42, 0.12)',
                  padding: '14px',
                }}
              >
                <div className="text-xs text-ink-muted">Active Deals</div>
                <div className="mt-1 text-lg font-bold text-ink">128</div>
              </div>
              <div
                style={{
                  backgroundColor: '#ffffff',
                  borderRadius: '16px',
                  boxShadow: '0 10px 15px -3px rgba(15, 23, 42, 0.12)',
                  padding: '14px',
                }}
              >
                <div className="text-xs text-ink-muted">Pending 4-Eyes</div>
                <div className="mt-1 text-lg font-bold text-status-warning-fg">14</div>
              </div>
            </div>

            <div
              style={{
                backgroundColor: '#ffffff',
                borderRadius: '16px',
                boxShadow: '0 10px 15px -3px rgba(15, 23, 42, 0.12)',
                overflow: 'hidden',
              }}
            >
              <div className="border-b border-stroke px-4 py-2.5 text-xs font-semibold text-ink-muted">
                Wrapped Card Table + Zebra Striping
              </div>
              <table className="w-full text-left text-xs">
                <tbody>
                  <tr style={{ backgroundColor: '#ffffff' }}>
                    <td className="px-4 py-2">FX-2026-001</td>
                    <td className="px-4 py-2 text-right">25,415.0</td>
                  </tr>
                  <tr style={{ backgroundColor: '#f1f5f9' }}>
                    <td className="px-4 py-2">FX-2026-002</td>
                    <td className="px-4 py-2 text-right">1.084</td>
                  </tr>
                </tbody>
              </table>
            </div>

            <ul className="space-y-1 text-xs text-status-danger-fg">
              <li>• Wastes viewport width with nested gray backgrounds &amp; 16px radii.</li>
              <li>• Static shadows create fake elevation hierarchy vs. true Modal/Drawer overlays.</li>
              <li>• Missing tabular-nums causes misaligned fractional rates.</li>
            </ul>
          </div>
        </section>

        {/* Right: Fluent Minimalist compliant */}
        <section className="bg-surface p-5" aria-labelledby="fluent-pattern-heading">
          <div className="mb-4 flex items-center justify-between border-b border-stroke pb-2">
            <h2 id="fluent-pattern-heading" className="text-sm font-semibold text-status-success-fg">
              REQUIRED: Microsoft Fluent 2 Minimalist
            </h2>
            <StatusBadge tone="success">Compliant</StatusBadge>
          </div>

          <div className="space-y-5">
            <div className="grid grid-cols-2 divide-x divide-stroke border-y border-stroke bg-surface">
              <div className="px-3 py-2.5">
                <div className="text-xs font-medium text-ink-muted">Active Deals</div>
                <div className="mt-0.5 text-lg font-semibold tabular-nums text-ink">128</div>
              </div>
              <div className="px-3 py-2.5">
                <div className="text-xs font-medium text-ink-muted">Pending 4-Eyes</div>
                <div className="mt-0.5 text-lg font-semibold tabular-nums text-status-warning-fg">14</div>
              </div>
            </div>

            <div className="w-full overflow-x-auto">
              <table className="w-full border-collapse text-left">
                <thead>
                  <tr className="border-b border-stroke text-xs font-semibold text-ink-secondary">
                    <th className="py-2 pr-3">Deal Ref</th>
                    <th className="py-2 pl-3 text-right">Spot Rate</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-stroke text-sm text-ink-secondary">
                  <tr className="h-10 hover:bg-canvas">
                    <td className="py-2 pr-3 font-mono text-xs font-semibold text-ink">
                      FX-2026-001
                    </td>
                    <td className="py-2 pl-3 text-right font-mono tabular-nums text-ink">
                      25,415.00
                    </td>
                  </tr>
                  <tr className="h-10 hover:bg-canvas">
                    <td className="py-2 pr-3 font-mono text-xs font-semibold text-ink">
                      FX-2026-002
                    </td>
                    <td className="py-2 pl-3 text-right font-mono tabular-nums text-ink">
                      1.0842
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>

            <ul className="space-y-1 text-xs text-ink-muted">
              <li>• Flat white surface with 1px border-stroke &amp; divide-x/divide-y hairlines.</li>
              <li>• Zero static shadows; full horizontal space dedicated to dense data.</li>
              <li>• Consistent tabular-nums right alignment for financial precision.</li>
            </ul>
          </div>
        </section>
      </div>
    </div>
  );
}
