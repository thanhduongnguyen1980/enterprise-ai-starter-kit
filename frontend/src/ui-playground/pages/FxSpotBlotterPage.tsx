import {
  Button as FluentButton,
  Select as FluentSelect,
  Menu,
  MenuItem,
  MenuList,
  MenuPopover,
  MenuTrigger,
  Table,
  TableBody,
  TableCell,
  TableHeader,
  TableHeaderCell,
  TableRow,
  mergeClasses,
} from '@fluentui/react-components';
import { Add20Regular, MoreHorizontal20Regular } from '@fluentui/react-icons';
import { useMemo, useState } from 'react';
import { CommandBar } from '../../components/ui/CommandBar';
import { useFlatTableStyles } from '../../components/ui/flatTableStyles';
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
  const tableStyles = useFlatTableStyles();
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
        subtitle="High-density Fluent Table blotter: 1px hairlines, Sentence-case headers, tabular-nums alignment, and string-only amounts."
        actions={
          <FluentButton
            appearance="primary"
            size="small"
            icon={<Add20Regular />}
            onClick={() => setLastAction('Triggered New FX Spot Deal capture workflow.')}
          >
            Capture Spot Deal
          </FluentButton>
        }
      />

      {/* Flat KPI Stat Strip */}
      <div className="grid grid-cols-2 divide-y divide-stroke border-b border-stroke bg-surface lg:grid-cols-4 lg:divide-x lg:divide-y-0">
        <div className="px-3 py-2.5">
          <div className="text-xs font-medium text-ink-muted">Visible Deals</div>
          <div className="mt-0.5 font-mono text-lg font-semibold tabular-nums text-ink">
            {filteredDeals.length}
          </div>
        </div>
        <div className="px-3 py-2.5">
          <div className="text-xs font-medium text-ink-muted">Pending 4-Eyes</div>
          <div className="mt-0.5 font-mono text-lg font-semibold tabular-nums text-status-warning-fg">
            {filteredDeals.filter((d) => d.status === 'PENDING_APPROVAL').length}
          </div>
        </div>
        <div className="px-3 py-2.5">
          <div className="text-xs font-medium text-ink-muted">STP Auto-Approved</div>
          <div className="mt-0.5 font-mono text-lg font-semibold tabular-nums text-status-success-fg">
            {filteredDeals.filter((d) => d.stpEligible).length}
          </div>
        </div>
        <div className="px-3 py-2.5">
          <div className="text-xs font-medium text-ink-muted">Value Date Convention</div>
          <div className="mt-0.5 font-mono text-sm font-semibold tabular-nums text-ink">
            T+2 (UTC)
          </div>
        </div>
      </div>

      {/* CommandBar */}
      <CommandBar>
        <label htmlFor="blotter-pair" className="text-xs font-medium text-ink-muted">
          Pair:
        </label>
        <FluentSelect
          id="blotter-pair"
          size="small"
          value={pairFilter}
          onChange={(_ev, data) => setPairFilter(data.value)}
        >
          <option value="ALL">All Pairs</option>
          <option value="USD/VND">USD/VND</option>
          <option value="EUR/VND">EUR/VND</option>
          <option value="EUR/USD">EUR/USD</option>
          <option value="JPY/VND">JPY/VND</option>
        </FluentSelect>

        <label htmlFor="blotter-status" className="ml-2 text-xs font-medium text-ink-muted">
          Status:
        </label>
        <FluentSelect
          id="blotter-status"
          size="small"
          value={statusFilter}
          onChange={(_ev, data) => setStatusFilter(data.value)}
        >
          <option value="ALL">All Statuses</option>
          <option value="DRAFT">DRAFT</option>
          <option value="PENDING_APPROVAL">PENDING_APPROVAL</option>
          <option value="APPROVED">APPROVED</option>
          <option value="CANCELLED">CANCELLED</option>
        </FluentSelect>

        {lastAction ? <span className="ml-auto text-xs text-brand-fg">{lastAction}</span> : null}
      </CommandBar>

      {/* Full-bleed Fluent Table */}
      <div className="w-full max-w-full overflow-x-auto pb-1">
        <Table
          size="small"
          aria-label="FX Spot deals blotter"
          className={mergeClasses(tableStyles.table, tableStyles.minW640)}
        >
          <TableHeader>
            <TableRow>
              <TableHeaderCell className={tableStyles.headerCell}>Deal Ref</TableHeaderCell>
              <TableHeaderCell className={tableStyles.headerCell}>Pair / Side</TableHeaderCell>
              <TableHeaderCell className={mergeClasses(tableStyles.headerCell, 'hidden md:table-cell')}>
                Desk
              </TableHeaderCell>
              <TableHeaderCell className={mergeClasses(tableStyles.headerCell, tableStyles.headerCellRight)}>
                Base Amount
              </TableHeaderCell>
              <TableHeaderCell className={mergeClasses(tableStyles.headerCell, tableStyles.headerCellRight)}>
                Spot Rate
              </TableHeaderCell>
              <TableHeaderCell
                className={mergeClasses(
                  tableStyles.headerCell,
                  tableStyles.headerCellRight,
                  'hidden lg:table-cell',
                )}
              >
                Counter Amount
              </TableHeaderCell>
              <TableHeaderCell className={tableStyles.headerCell}>Status</TableHeaderCell>
              <TableHeaderCell
                className={mergeClasses(
                  tableStyles.headerCell,
                  tableStyles.headerCellRight,
                  'hidden xl:table-cell',
                )}
              >
                Captured (UTC)
              </TableHeaderCell>
              <TableHeaderCell className={mergeClasses(tableStyles.headerCell, tableStyles.headerCellRight)}>
                Actions
              </TableHeaderCell>
            </TableRow>
          </TableHeader>
          <TableBody>
            {filteredDeals.map((deal) => (
              <TableRow key={deal.dealRef}>
                <TableCell className={mergeClasses(tableStyles.cell, 'whitespace-nowrap font-mono text-xs font-semibold text-ink')}>
                  {deal.dealRef}
                </TableCell>
                <TableCell className={mergeClasses(tableStyles.cell, 'whitespace-nowrap')}>
                  <span className="font-semibold text-ink">{deal.pair}</span>{' '}
                  <span className="text-xs font-medium text-ink-muted">{deal.side}</span>
                </TableCell>
                <TableCell className={mergeClasses(tableStyles.cell, 'hidden whitespace-nowrap font-mono text-xs text-ink-muted md:table-cell')}>
                  {deal.desk}
                </TableCell>
                <TableCell className={mergeClasses(tableStyles.cell, 'whitespace-nowrap text-right font-mono tabular-nums text-ink')}>
                  {formatMoneyString(deal.baseAmount, deal.baseCcy)}
                </TableCell>
                <TableCell className={mergeClasses(tableStyles.cell, 'whitespace-nowrap text-right font-mono tabular-nums text-ink')}>
                  {deal.spotRate}
                </TableCell>
                <TableCell className={mergeClasses(tableStyles.cell, 'hidden whitespace-nowrap text-right font-mono tabular-nums text-ink lg:table-cell')}>
                  {formatMoneyString(deal.counterAmount, deal.quoteCcy)}
                </TableCell>
                <TableCell className={tableStyles.cell}>
                  <StatusBadge tone={STATUS_TONE[deal.status]}>{deal.status}</StatusBadge>
                </TableCell>
                <TableCell className={mergeClasses(tableStyles.cell, 'hidden whitespace-nowrap text-right font-mono text-xs tabular-nums text-ink-muted xl:table-cell')}>
                  {formatUtcDateTime(deal.createdAtUtc)}
                </TableCell>
                <TableCell className={mergeClasses(tableStyles.cell, 'whitespace-nowrap text-right')}>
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
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      </div>
    </div>
  );
}
