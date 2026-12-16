import { useState } from 'react';
import { Button } from '../../components/ui/Button';
import { CommandBar } from '../../components/ui/CommandBar';
import { PageHeader } from '../../components/ui/PageHeader';
import { StatusBadge } from '../../components/ui/StatusBadge';

type PivotTab = 'all' | 'pending' | 'approved';

const TABS: readonly { id: PivotTab; label: string; count: number }[] = [
  { id: 'all', label: 'All Deals', count: 42 },
  { id: 'pending', label: 'Pending 4-Eyes', count: 6 },
  { id: 'approved', label: 'Approved / STP', count: 36 },
];

export function DataFilterToolbarLayoutView() {
  const [activeTab, setActiveTab] = useState<PivotTab>('all');
  const [deskFilter, setDeskFilter] = useState('ALL');

  return (
    <div className="space-y-6">
      <PageHeader
        title="CommandBar, Fluent Pivot Tabs & KPI Stat Strip"
        subtitle="Standard header stack for operational list views without boxed KPI cards or pill tabs."
        actions={
          <>
            <Button variant="secondary">Export CSV</Button>
            <Button variant="primary">New FX Spot Deal</Button>
          </>
        }
      />

      {/* Fluent Pivot underline tabs */}
      <div
        role="tablist"
        aria-label="Deal status pivot"
        className="flex flex-wrap gap-6 border-b border-slate-200"
      >
        {TABS.map((tab) => {
          const active = tab.id === activeTab;
          return (
            <button
              key={tab.id}
              type="button"
              role="tab"
              aria-selected={active}
              onClick={() => setActiveTab(tab.id)}
              className={`-mb-px border-b-2 pb-2.5 text-sm transition-colors ${
                active
                  ? 'border-blue-700 font-semibold text-slate-900'
                  : 'border-transparent font-normal text-slate-600 hover:text-slate-900'
              }`}
            >
              {tab.label}{' '}
              <span className="ml-1 font-mono text-xs tabular-nums text-slate-500">
                ({tab.count})
              </span>
            </button>
          );
        })}
      </div>

      {/* KPI Stat Strip */}
      <div className="grid grid-cols-2 divide-y divide-slate-200 border-b border-slate-200 bg-white lg:grid-cols-4 lg:divide-x lg:divide-y-0">
        <div className="px-4 py-3">
          <div className="text-xs font-medium text-slate-600">Total Spot Volume</div>
          <div className="mt-1 font-mono text-lg font-semibold tabular-nums text-slate-900">
            14,820,000.00 USD
          </div>
        </div>
        <div className="px-4 py-3">
          <div className="text-xs font-medium text-slate-600">Pending Maker-Checker</div>
          <div className="mt-1 font-mono text-lg font-semibold tabular-nums text-amber-700">6</div>
        </div>
        <div className="px-4 py-3">
          <div className="text-xs font-medium text-slate-600">STP Auto-Approved</div>
          <div className="mt-1 font-mono text-lg font-semibold tabular-nums text-emerald-700">
            85.7%
          </div>
        </div>
        <div className="px-4 py-3">
          <div className="text-xs font-medium text-slate-600">Limit Hook Status</div>
          <div className="mt-1">
            <StatusBadge tone="neutral">SKIPPED_MVP</StatusBadge>
          </div>
        </div>
      </div>

      {/* CommandBar */}
      <CommandBar>
        <label htmlFor="playground-desk-filter" className="text-xs font-medium text-slate-600">
          Desk:
        </label>
        <select
          id="playground-desk-filter"
          value={deskFilter}
          onChange={(e) => setDeskFilter(e.target.value)}
          className="h-8 rounded border border-slate-300 bg-white px-2 text-sm text-slate-900 focus:border-blue-700 focus:outline-none focus:ring-1 focus:ring-blue-700"
        >
          <option value="ALL">All Desks</option>
          <option value="FX_HCM">FX_HCM</option>
          <option value="FX_HN">FX_HN</option>
        </select>
        <Button variant="ghost" onClick={() => setDeskFilter('ALL')}>
          Reset Filters
        </Button>
        <span className="ml-auto text-xs text-slate-600">
          Active pivot: <strong className="text-slate-900">{activeTab}</strong> • Desk:{' '}
          <code className="font-mono">{deskFilter}</code>
        </span>
      </CommandBar>
    </div>
  );
}
