import { useState } from 'react';
import { PageHeader } from '../../components/ui/PageHeader';
import { StatusBadge } from '../../components/ui/StatusBadge';

const MOCK_NAV = [
  { id: 'overview', label: 'FX Deal Blotter', badge: '14' },
  { id: 'capture', label: 'Deal Capture', badge: null },
  { id: 'books', label: 'Books & STP Policy', badge: null },
  { id: 'audit', label: 'Audit Trail', badge: null },
] as const;

export function WorkspaceShellLayoutView() {
  const [activeId, setActiveId] = useState<string>('overview');

  return (
    <div className="space-y-6">
      <PageHeader
        title="Workspace App Shell Layout"
        subtitle="Reference blueprint matching src/routes/AppLayout.tsx: h-12 Header + w-60 bg-slate-50 Left Rail + flat white main."
      />

      <div className="border border-slate-200 bg-white">
        {/* Top Header */}
        <div className="flex h-12 items-center justify-between border-b border-slate-200 bg-white px-4">
          <div className="flex items-center gap-2.5">
            <div className="flex h-7 w-7 items-center justify-center rounded bg-blue-700 text-xs font-bold text-white">
              TFX
            </div>
            <span className="text-sm font-semibold text-slate-900">Treasury FX Engine</span>
            <span className="hidden text-xs text-slate-400 sm:inline">Desk: FX_HCM</span>
          </div>
          <div className="flex items-center gap-3">
            <StatusBadge tone="info">FO_TRADER</StatusBadge>
            <span className="text-xs font-medium text-slate-700">trader_hcm01</span>
          </div>
        </div>

        {/* Body */}
        <div className="flex min-h-[280px] flex-col md:flex-row">
          <div className="w-full shrink-0 border-b border-slate-200 bg-slate-50 md:w-60 md:border-b-0 md:border-r">
            <nav aria-label="Sample shell navigation" className="flex flex-col py-2">
              {MOCK_NAV.map((item) => {
                const active = item.id === activeId;
                return (
                  <button
                    key={item.id}
                    type="button"
                    onClick={() => setActiveId(item.id)}
                    className={`flex w-full items-center justify-between border-l-2 px-4 py-2 text-left text-sm transition-colors ${
                      active
                        ? 'border-blue-700 bg-slate-200/60 font-semibold text-slate-900'
                        : 'border-transparent font-normal text-slate-600 hover:bg-slate-100 hover:text-slate-900'
                    }`}
                  >
                    <span>{item.label}</span>
                    {item.badge ? (
                      <span className="font-mono text-xs tabular-nums text-slate-600">
                        {item.badge}
                      </span>
                    ) : null}
                  </button>
                );
              })}
            </nav>
          </div>

          <div className="min-w-0 flex-1 bg-white p-6">
            <div className="border-b border-slate-200 pb-3">
              <h3 className="text-base font-semibold text-slate-900">
                Active Region: {MOCK_NAV.find((n) => n.id === activeId)?.label}
              </h3>
              <p className="mt-1 text-xs text-slate-600">
                Left rail uses bg-slate-50 + 1px border-r border-slate-200; active item uses
                border-l-2 border-blue-700.
              </p>
            </div>
            <div className="mt-4 text-sm text-slate-700">
              Main workspace canvas remains pure <code className="font-mono">bg-white</code> with{' '}
              <code className="font-mono">px-4 py-5 md:px-8 md:py-6</code> padding and zero boxed
              wrappers.
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
