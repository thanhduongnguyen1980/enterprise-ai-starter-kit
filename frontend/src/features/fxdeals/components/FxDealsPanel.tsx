import {
  Select as FluentSelect,
  Spinner,
  Table,
  TableBody,
  TableCell,
  TableHeader,
  TableHeaderCell,
  TableRow,
  Tag,
  mergeClasses,
} from '@fluentui/react-components';
import { Add20Regular, ArrowClockwise20Regular, Eye20Regular } from '@fluentui/react-icons';
import { useState } from 'react';
import { Button } from '../../../components/ui/Button';
import { CommandBar } from '../../../components/ui/CommandBar';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
import { useFlatTableStyles } from '../../../components/ui/flatTableStyles';
import { PageHeader } from '../../../components/ui/PageHeader';
import { StatusBadge } from '../../../components/ui/StatusBadge';
import { StatusBanner } from '../../../components/ui/StatusBanner';
import { formatMoneyString } from '../../../lib/formatMoney';
import { useAuth } from '../../auth/context/AuthProvider';
import { useFxDeals } from '../api/useFxDeals';
import { notifyFxDealsUpdated } from '../api/usePendingApprovals';
import {
  TRADE_STATUS_OPTIONS,
  isTradeLifecycleStatus,
  tradeStatusTone,
  type FxDealDetail,
  type TradeLifecycleStatus,
} from '../types';
import { FxDealCaptureModal } from './FxDealCaptureModal';
import { FxDealDetailDrawer } from './FxDealDetailDrawer';

export interface FxDealsPanelProps {
  initialStatus?: TradeLifecycleStatus | 'ALL';
}

export function FxDealsPanel({ initialStatus }: FxDealsPanelProps = {}) {
  const tableStyles = useFlatTableStyles();
  const { hasAuthority } = useAuth();
  const canCreate = hasAuthority('FX_DEAL_CREATE');
  const isGlobalRead = hasAuthority('FX_DEAL_GLOBAL_READ');

  const {
    filters,
    dealsPage,
    books,
    currencyPairs,
    counterparties,
    loading,
    error,
    updateFilters,
    reload,
  } = useFxDeals({ initialStatus });

  const [captureOpen, setCaptureOpen] = useState(false);
  const [editingDeal, setEditingDeal] = useState<FxDealDetail | null>(null);
  const [inspectDealId, setInspectDealId] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);

  const pendingCount = dealsPage.items.filter((d) => d.tradeStatus === 'PENDING_APPROVAL').length;
  const bookedCount = dealsPage.items.filter((d) => d.tradeStatus === 'BOOKED').length;
  const stpCount = dealsPage.items.filter((d) => d.approvalMode === 'STP_AUTO').length;

  function handleDealSaved(saved: FxDealDetail, isEdit: boolean) {
    setCaptureOpen(false);
    setEditingDeal(null);
    setInspectDealId(saved.dealId);
    setSuccessMessage(
      isEdit
        ? `Draft deal ${saved.dealRef} updated (v${saved.version}).`
        : `FX Spot deal ${saved.dealRef} captured in DRAFT state.`,
    );
    void reload();
    notifyFxDealsUpdated();
  }

  function handleDealMutated(_updated: FxDealDetail, message: string) {
    setSuccessMessage(message);
    void reload();
    notifyFxDealsUpdated();
  }

  return (
    <div className="space-y-4">
      <PageHeader
        title={
          <span className="flex flex-wrap items-center gap-2">
            <span>FX Spot Deals Blotter</span>
            <Tag size="small" appearance="outline">
              {isGlobalRead ? 'Cross-Desk Oversight' : 'Desk Scoped'}
            </Tag>
          </span>
        }
        subtitle="Capture, submit, 4-eyes Maker-Checker approve/reject, or STP auto-book FX Spot deals with transactional idempotency & outbox events."
        actions={
          <>
            <Button
              variant="secondary"
              size="small"
              icon={<ArrowClockwise20Regular />}
              onClick={() => void reload()}
              disabled={loading}
            >
              Refresh
            </Button>
            {canCreate && (
              <Button
                variant="primary"
                size="small"
                icon={<Add20Regular />}
                onClick={() => {
                  setEditingDeal(null);
                  setSuccessMessage(null);
                  setCaptureOpen(true);
                }}
              >
                Capture Spot Deal
              </Button>
            )}
          </>
        }
      />

      {/* Flat KPI Stat Strip */}
      <div className="grid grid-cols-2 divide-y divide-stroke border-b border-stroke bg-surface lg:grid-cols-4 lg:divide-x lg:divide-y-0">
        <div className="px-3 py-2.5">
          <div className="text-xs font-medium text-ink-muted">Total Matching Deals</div>
          <div className="mt-0.5 font-mono text-lg font-semibold tabular-nums text-ink">
            {dealsPage.totalElements}
          </div>
        </div>
        <div className="px-3 py-2.5">
          <div className="text-xs font-medium text-ink-muted">Pending 4-Eyes (Page)</div>
          <div className="mt-0.5 font-mono text-lg font-semibold tabular-nums text-status-warning-fg">
            {pendingCount}
          </div>
        </div>
        <div className="px-3 py-2.5">
          <div className="text-xs font-medium text-ink-muted">Booked (Page)</div>
          <div className="mt-0.5 font-mono text-lg font-semibold tabular-nums text-status-success-fg">
            {bookedCount}
          </div>
        </div>
        <div className="px-3 py-2.5">
          <div className="text-xs font-medium text-ink-muted">STP Auto-Booked (Page)</div>
          <div className="mt-0.5 font-mono text-lg font-semibold tabular-nums text-ink">
            {stpCount}
          </div>
        </div>
      </div>

      {/* Filter CommandBar */}
      <CommandBar>
        <label htmlFor="fx-filter-status" className="text-xs font-medium text-ink-muted">
          Status:
        </label>
        <FluentSelect
          id="fx-filter-status"
          size="small"
          value={filters.status}
          onChange={(_ev, data) => {
            if (data.value === 'ALL') {
              updateFilters({ status: 'ALL' });
            } else if (isTradeLifecycleStatus(data.value)) {
              updateFilters({ status: data.value });
            }
          }}
        >
          <option value="ALL">All Statuses</option>
          {TRADE_STATUS_OPTIONS.map((st) => (
            <option key={st} value={st}>
              {st}
            </option>
          ))}
        </FluentSelect>

        <label htmlFor="fx-filter-pair" className="ml-2 text-xs font-medium text-ink-muted">
          Pair:
        </label>
        <FluentSelect
          id="fx-filter-pair"
          size="small"
          value={filters.currencyPair}
          onChange={(_ev, data) => updateFilters({ currencyPair: data.value })}
        >
          <option value="ALL">All Pairs</option>
          {currencyPairs.map((pair) => (
            <option key={pair.pairId} value={pair.symbol}>
              {pair.symbol}
            </option>
          ))}
        </FluentSelect>

        <label htmlFor="fx-filter-book" className="ml-2 text-xs font-medium text-ink-muted">
          Book:
        </label>
        <FluentSelect
          id="fx-filter-book"
          size="small"
          value={filters.bookId}
          onChange={(_ev, data) => updateFilters({ bookId: data.value })}
        >
          <option value="ALL">All Books</option>
          {books.map((book) => (
            <option key={book.bookId} value={book.bookId}>
              {book.code} ({book.deskCode})
            </option>
          ))}
        </FluentSelect>
      </CommandBar>

      {error && <ErrorBanner problem={error} />}

      {successMessage && (
        <StatusBanner tone="success" className="font-medium">
          {successMessage}
        </StatusBanner>
      )}

      {loading ? (
        <div
          role="status"
          className="flex items-center justify-center gap-2.5 py-12 text-sm text-ink-muted"
        >
          <Spinner size="small" aria-hidden="true" />
          <span>Loading FX Spot blotter...</span>
        </div>
      ) : dealsPage.items.length === 0 ? (
        <div className="border-y border-stroke py-10 text-center text-sm text-ink-muted">
          No FX Spot deals found matching the current filters.
        </div>
      ) : (
        <>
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
                  <TableHeaderCell
                    className={mergeClasses(tableStyles.headerCell, 'hidden md:table-cell')}
                  >
                    Desk / Book
                  </TableHeaderCell>
                  <TableHeaderCell
                    className={mergeClasses(tableStyles.headerCell, 'hidden lg:table-cell')}
                  >
                    Counterparty
                  </TableHeaderCell>
                  <TableHeaderCell
                    className={mergeClasses(tableStyles.headerCell, tableStyles.headerCellRight)}
                  >
                    Base Amount
                  </TableHeaderCell>
                  <TableHeaderCell
                    className={mergeClasses(tableStyles.headerCell, tableStyles.headerCellRight)}
                  >
                    Spot Rate
                  </TableHeaderCell>
                  <TableHeaderCell
                    className={mergeClasses(
                      tableStyles.headerCell,
                      tableStyles.headerCellRight,
                      'hidden xl:table-cell',
                    )}
                  >
                    Quote Amount
                  </TableHeaderCell>
                  <TableHeaderCell
                    className={mergeClasses(
                      tableStyles.headerCell,
                      tableStyles.headerCellRight,
                      'hidden sm:table-cell',
                    )}
                  >
                    Value Date
                  </TableHeaderCell>
                  <TableHeaderCell className={tableStyles.headerCell}>Status</TableHeaderCell>
                  <TableHeaderCell
                    className={mergeClasses(tableStyles.headerCell, tableStyles.headerCellRight)}
                  >
                    Actions
                  </TableHeaderCell>
                </TableRow>
              </TableHeader>
              <TableBody>
                {dealsPage.items.map((deal) => (
                  <TableRow key={deal.dealId} className="hover:bg-surface-subtle">
                    <TableCell
                      className={mergeClasses(
                        tableStyles.cell,
                        'whitespace-nowrap font-mono text-xs font-semibold text-ink',
                      )}
                    >
                      {deal.dealRef}
                    </TableCell>
                    <TableCell className={mergeClasses(tableStyles.cell, 'whitespace-nowrap')}>
                      <span className="font-semibold text-ink">{deal.currencyPair}</span>{' '}
                      <span className="text-xs font-medium text-ink-muted">{deal.direction}</span>
                    </TableCell>
                    <TableCell
                      className={mergeClasses(
                        tableStyles.cell,
                        'hidden whitespace-nowrap font-mono text-xs text-ink-muted md:table-cell',
                      )}
                    >
                      {deal.deskCode} / {deal.bookCode}
                    </TableCell>
                    <TableCell
                      className={mergeClasses(
                        tableStyles.cell,
                        'hidden whitespace-nowrap font-mono text-xs text-ink-secondary lg:table-cell',
                      )}
                    >
                      {deal.counterpartyCode}
                    </TableCell>
                    <TableCell
                      className={mergeClasses(
                        tableStyles.cell,
                        'whitespace-nowrap text-right font-mono text-xs tabular-nums text-ink',
                      )}
                    >
                      {formatMoneyString(deal.baseAmount, deal.baseCurrency)}
                    </TableCell>
                    <TableCell
                      className={mergeClasses(
                        tableStyles.cell,
                        'whitespace-nowrap text-right font-mono text-xs tabular-nums text-ink',
                      )}
                    >
                      {deal.dealRate}
                    </TableCell>
                    <TableCell
                      className={mergeClasses(
                        tableStyles.cell,
                        'hidden whitespace-nowrap text-right font-mono text-xs tabular-nums text-ink xl:table-cell',
                      )}
                    >
                      {formatMoneyString(deal.quoteAmount, deal.quoteCurrency)}
                    </TableCell>
                    <TableCell
                      className={mergeClasses(
                        tableStyles.cell,
                        'hidden whitespace-nowrap text-right font-mono text-xs tabular-nums text-ink-muted sm:table-cell',
                      )}
                    >
                      {deal.valueDate}
                    </TableCell>
                    <TableCell className={mergeClasses(tableStyles.cell, 'whitespace-nowrap')}>
                      <div className="flex items-center gap-1.5">
                        <StatusBadge tone={tradeStatusTone(deal.tradeStatus)}>
                          {deal.tradeStatus}
                        </StatusBadge>
                        {deal.approvalMode === 'STP_AUTO' && (
                          <Tag size="extra-small" appearance="outline">
                            STP
                          </Tag>
                        )}
                      </div>
                    </TableCell>
                    <TableCell
                      className={mergeClasses(tableStyles.cell, 'whitespace-nowrap text-right')}
                    >
                      <Button
                        variant="ghost"
                        size="small"
                        icon={<Eye20Regular />}
                        onClick={() => setInspectDealId(deal.dealId)}
                      >
                        Inspect
                      </Button>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </div>

          {dealsPage.totalPages > 1 && (
            <div className="flex items-center justify-between border-t border-stroke pt-3 text-xs text-ink-muted">
              <span className="tabular-nums">
                Page {dealsPage.page + 1} of {dealsPage.totalPages}
              </span>
              <div className="flex items-center gap-2">
                <Button
                  variant="secondary"
                  size="small"
                  disabled={dealsPage.page <= 0 || loading}
                  onClick={() => updateFilters({ page: dealsPage.page - 1 })}
                >
                  Previous
                </Button>
                <Button
                  variant="secondary"
                  size="small"
                  disabled={dealsPage.page + 1 >= dealsPage.totalPages || loading}
                  onClick={() => updateFilters({ page: dealsPage.page + 1 })}
                >
                  Next
                </Button>
              </div>
            </div>
          )}
        </>
      )}

      {captureOpen && (
        <FxDealCaptureModal
          books={books}
          currencyPairs={currencyPairs}
          counterparties={counterparties}
          editingDeal={editingDeal}
          onSaved={handleDealSaved}
          onClose={() => {
            setCaptureOpen(false);
            setEditingDeal(null);
          }}
        />
      )}

      {inspectDealId && (
        <FxDealDetailDrawer
          dealId={inspectDealId}
          onEditDraft={(deal) => {
            setInspectDealId(null);
            setEditingDeal(deal);
            setCaptureOpen(true);
          }}
          onMutated={handleDealMutated}
          onClose={() => setInspectDealId(null)}
        />
      )}
    </div>
  );
}
