import { useMemo, useState } from 'react';
import {
  Button as FluentButton,
  Menu,
  MenuItem,
  MenuList,
  MenuPopover,
  MenuTrigger,
} from '@fluentui/react-components';
import { Add20Regular, MoreHorizontal20Regular } from '@fluentui/react-icons';
import { CommandBar } from '../../components/ui/CommandBar';
import { PageHeader } from '../../components/ui/PageHeader';
import { StatusBadge, type BadgeTone } from '../../components/ui/StatusBadge';
import { formatMoneyString } from '../../lib/formatMoney';
import { formatUtcDateTime } from '../../lib/formatUtcDate';

type DealStatus = 'DRAFT' | 'PENDING_APPROVAL' | 'APPROVED' | 'CANCELLED';

interface MockFxDeal {
  dealRef: string;
  pair: 'USD/VND' | 'EUR/VND' | 'EUR/USD' | 'JPY/VND';
  side: 'BUY' | 'SELL';
  desk: 'FX_HCM' | 'FX_HN';
  baseAmount: string;
  baseCcy: string;
  spotRate: string;
  counterAmount: string;
  quoteCcy: string;
  status: DealStatus;
  stpEligible: boolean;
  createdAtUtc: string;
}

const MOCK_DEALS: readonly MockFxDeal[] = [
  {
    dealRef: 'FX-2026-0148',
    pair: 'USD/VND',
    side: 'BUY',
    desk: 'FX_HCM',
    baseAmount: '1250000.00',
    baseCcy: 'USD',
    spotRate: '25415.00',
    counterAmount: '31768750000',
    quoteCcy: 'VND',
    status: 'PENDING_APPROVAL',
    stpEligible: false,
    createdAtUtc: '2026-12-17T03:15:42Z',
  },
  {
    dealRef: 'FX-2026-0147',
    pair: 'EUR/USD',
    side: 'SELL',
    desk: 'FX_HCM',
    baseAmount: '40000.00',
    baseCcy: 'EUR',
    spotRate: '1.0842',
    counterAmount: '43368.00',
    quoteCcy: 'USD',
    status: 'APPROVED',
    stpEligible: true,
    createdAtUtc: '2026-12-17T02:58:10Z',
  },
  {
    dealRef: 'FX-2026-0146',
    pair: 'JPY/VND',
    side: 'BUY',
    desk: 'FX_HN',
    baseAmount: '45000000',
    baseCcy: 'JPY',
    spotRate: '164.85',
    counterAmount: '7418250000',
    quoteCcy: 'VND',
    status: 'DRAFT',
    stpEligible: false,
    createdAtUtc: '2026-12-17T02:41:03Z',
  },
  {
    dealRef: 'FX-2026-0145',
    pair: 'EUR/VND',
    side: 'SELL',
    desk: 'FX_HN',
    baseAmount: '180000.00',
    baseCcy: 'EUR',
    spotRate: '27550.00',
    counterAmount: '4959000000',
    quoteCcy: 'VND',
    status: 'CANCELLED',
    stpEligible: false,
    createdAtUtc: '2026-12-17T01:12:19Z',
  },
];

const STATUS_TONE: Record<DealStatus, BadgeTone> = {
  DRAFT: 'neutral',
  PENDING_APPROVAL: 'warning',
  APPROVED: 'success',
  CANCELLED: 'danger',
};

export function FxSpotBlotterPage() {
  const [pairFilter, setPairFilter] = useState<string>('ALL');
  const [statusFilter, setStatusFilter] = useState<string>('ALL');
  const [lastAction, setLastAction] = useState<string | null>(null);

  const filteredDeals = useMemo(() => {
    return MOCK_DEALS.filter((deal) => {
      const pairOk = pairFilter === 'ALL' || deal.pair === pairFilter;
      const statusOk = statusFilter === 'ALL' || deal.status === statusFilter;
      return pairOk && statusOk;
    });
  }, [pairFilter, statusFilter]);

  return (
    <div className="space-y-4">
      <PageHeader
        title="FX Spot Deal Blotter"
        subtitle="High-density operational blotter: 1px hairlines, zero zebra striping, tabular-nums alignment, and string-only amounts."
        actions={
          <FluentButton
            appearance="primary"
            icon={<Add20Regular />}
            onClick={() => setLastAction('Triggered New FX Spot Deal capture workflow.')}
          >
            Capture Spot Deal
          </FluentButton>
        }
      />

      {/* Flat KPI Stat Strip */}
      <div className="grid grid-cols-2 divide-y divide-slate-200 border-b border-slate-200 bg-white lg:grid-cols-4 lg:divide-x lg:divide-y-0">
        <div className="px-3 py-2.5">
          <div className="text-xs font-medium text-slate-600">Visible Deals</div>
          <div className="mt-0.5 font-mono text-lg font-semibold tabular-nums text-slate-900">
            {filteredDeals.length}
          </div>
        </div>
        <div className="px-3 py-2.5">
          <div className="text-xs font-medium text-slate-600">Pending 4-Eyes</div>
          <div className="mt-0.5 font-mono text-lg font-semibold tabular-nums text-amber-700">
            {filteredDeals.filter((d) => d.status === 'PENDING_APPROVAL').length}
          </div>
        </div>
        <div className="px-3 py-2.5">
          <div className="text-xs font-medium text-slate-600">STP Auto-Approved</div>
          <div className="mt-0.5 font-mono text-lg font-semibold tabular-nums text-emerald-700">
            {filteredDeals.filter((d) => d.stpEligible).length}
          </div>
        </div>
        <div className="px-3 py-2.5">
          <div className="text-xs font-medium text-slate-600">Value Date Convention</div>
          <div className="mt-0.5 font-mono text-sm font-semibold tabular-nums text-slate-900">
            T+2 (UTC)
          </div>
        </div>
      </div>

      {/* CommandBar */}
      <CommandBar>
        <label htmlFor="blotter-pair" className="text-xs font-medium text-slate-600">
          Pair:
        </label>
        <select
          id="blotter-pair"
          value={pairFilter}
          onChange={(e) => setPairFilter(e.target.value)}
          className="h-8 rounded border border-slate-300 bg-white px-2 text-sm text-slate-900 focus:border-blue-700 focus:outline-none focus:ring-1 focus:ring-blue-700"
        >
          <option value="ALL">All Pairs</option>
          <option value="USD/VND">USD/VND</option>
          <option value="EUR/VND">EUR/VND</option>
          <option value="EUR/USD">EUR/USD</option>
          <option value="JPY/VND">JPY/VND</option>
        </select>

        <label htmlFor="blotter-status" className="ml-2 text-xs font-medium text-slate-600">
          Status:
        </label>
        <select
          id="blotter-status"
          value={statusFilter}
          onChange={(e) => setStatusFilter(e.target.value)}
          className="h-8 rounded border border-slate-300 bg-white px-2 text-sm text-slate-900 focus:border-blue-700 focus:outline-none focus:ring-1 focus:ring-blue-700"
        >
          <option value="ALL">All Statuses</option>
          <option value="DRAFT">DRAFT</option>
          <option value="PENDING_APPROVAL">PENDING_APPROVAL</option>
          <option value="APPROVED">APPROVED</option>
          <option value="CANCELLED">CANCELLED</option>
        </select>

        {lastAction ? (
          <span className="ml-auto text-xs text-blue-700">{lastAction}</span>
        ) : null}
      </CommandBar>

      {/* Full-bleed flat table */}
      <div className="w-full overflow-x-auto">
        <table className="w-full border-collapse text-left">
          <thead>
            <tr className="border-b border-slate-200 bg-white text-xs font-semibold uppercase tracking-wider text-slate-600">
              <th className="py-2 pr-3">Deal Ref</th>
              <th className="px-3 py-2">Pair / Side</th>
              <th className="hidden px-3 py-2 md:table-cell">Desk</th>
              <th className="px-3 py-2 text-right">Base Amount</th>
              <th className="px-3 py-2 text-right">Spot Rate</th>
              <th className="hidden px-3 py-2 text-right lg:table-cell">Counter Amount</th>
              <th className="px-3 py-2">Status</th>
              <th className="hidden px-3 py-2 text-right xl:table-cell">Captured (UTC)</th>
              <th className="py-2 pl-3 text-right">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-200 text-sm text-slate-800">
            {filteredDeals.map((deal) => (
              <tr key={deal.dealRef} className="h-10 transition-colors hover:bg-slate-50">
                <td className="py-2 pr-3 font-mono text-xs font-semibold text-slate-900">
                  {deal.dealRef}
                </td>
                <td className="px-3 py-2">
                  <span className="font-semibold text-slate-900">{deal.pair}</span>{' '}
                  <span className="text-xs font-medium text-slate-600">{deal.side}</span>
                </td>
                <td className="hidden px-3 py-2 font-mono text-xs text-slate-600 md:table-cell">
                  {deal.desk}
                </td>
                <td className="px-3 py-2 text-right font-mono tabular-nums text-slate-900">
                  {formatMoneyString(deal.baseAmount, deal.baseCcy)}
                </td>
                <td className="px-3 py-2 text-right font-mono tabular-nums text-slate-900">
                  {deal.spotRate}
                </td>
                <td className="hidden px-3 py-2 text-right font-mono tabular-nums text-slate-900 lg:table-cell">
                  {formatMoneyString(deal.counterAmount, deal.quoteCcy)}
                </td>
                <td className="px-3 py-2">
                  <StatusBadge tone={STATUS_TONE[deal.status]}>{deal.status}</StatusBadge>
                </td>
                <td className="hidden px-3 py-2 text-right font-mono text-xs tabular-nums text-slate-600 xl:table-cell">
                  {formatUtcDateTime(deal.createdAtUtc)}
                </td>
                <td className="py-2 pl-3 text-right">
                  <Menu>
                    <MenuTrigger disableButtonEnhancement>
                      <FluentButton
                        appearance="subtle"
                        size="small"
                        aria-label={`Actions for ${deal.dealRef}`}
                        icon={<MoreHorizontal20Regular />}
                      />
                    </MenuTrigger>
                    <MenuPopover>
                      <MenuList>
                        <MenuItem onClick={() => setLastAction(`Inspecting ${deal.dealRef}`)}>
                          Inspect Deal
                        </MenuItem>
                        <MenuItem onClick={() => setLastAction(`Submitted ${deal.dealRef}`)}>
                          Submit for 4-Eyes
                        </MenuItem>
                      </MenuList>
                    </MenuPopover>
                  </Menu>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
