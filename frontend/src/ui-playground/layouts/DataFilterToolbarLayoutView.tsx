import { Select as FluentSelect, Tab, TabList } from '@fluentui/react-components';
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
        subtitle="Standard header stack for operational list views using Fluent TabList, Fluent Select, and flat hairline dividers."
        actions={
          <>
            <Button variant="secondary" size="small">
              Export CSV
            </Button>
            <Button variant="primary" size="small">
              New FX Spot Deal
            </Button>
          </>
        }
      />

      {/* Fluent 2 TabList */}
      <div className="border-b border-stroke">
        <TabList
          size="small"
          aria-label="Deal status pivot"
          selectedValue={activeTab}
          onTabSelect={(_ev, data) => setActiveTab(data.value as PivotTab)}
        >
          {TABS.map((tab) => (
            <Tab key={tab.id} value={tab.id}>
              {tab.label}{' '}
              <span className="ml-1 font-mono text-xs tabular-nums text-ink-muted">
                ({tab.count})
              </span>
            </Tab>
          ))}
        </TabList>
      </div>

      {/* KPI Stat Strip */}
      <div className="grid grid-cols-2 divide-y divide-stroke border-b border-stroke bg-surface lg:grid-cols-4 lg:divide-x lg:divide-y-0">
        <div className="px-4 py-3">
          <div className="text-xs font-medium text-ink-muted">Total Spot Volume</div>
          <div className="mt-1 font-mono text-lg font-semibold tabular-nums text-ink">
            14,820,000.00 USD
          </div>
        </div>
        <div className="px-4 py-3">
          <div className="text-xs font-medium text-ink-muted">Pending Maker-Checker</div>
          <div className="mt-1 font-mono text-lg font-semibold tabular-nums text-status-warning-fg">
            6
          </div>
        </div>
        <div className="px-4 py-3">
          <div className="text-xs font-medium text-ink-muted">STP Auto-Approved</div>
          <div className="mt-1 font-mono text-lg font-semibold tabular-nums text-status-success-fg">
            85.7%
          </div>
        </div>
        <div className="px-4 py-3">
          <div className="text-xs font-medium text-ink-muted">Limit Hook Status</div>
          <div className="mt-1">
            <StatusBadge tone="neutral">SKIPPED_MVP</StatusBadge>
          </div>
        </div>
      </div>

      {/* CommandBar with Fluent Select */}
      <CommandBar>
        <label htmlFor="playground-desk-filter" className="text-xs font-medium text-ink-muted">
          Desk:
        </label>
        <FluentSelect
          id="playground-desk-filter"
          size="small"
          value={deskFilter}
          onChange={(_ev, data) => setDeskFilter(data.value)}
        >
          <option value="ALL">All Desks</option>
          <option value="FX_HCM">FX_HCM</option>
          <option value="FX_HN">FX_HN</option>
        </FluentSelect>
        <Button variant="ghost" size="small" onClick={() => setDeskFilter('ALL')}>
          Reset Filters
        </Button>
        <span className="ml-auto text-xs text-ink-muted">
          Active pivot: <strong className="text-ink">{activeTab}</strong> · Desk:{' '}
          <code className="font-mono">{deskFilter}</code>
        </span>
      </CommandBar>
    </div>
  );
}
