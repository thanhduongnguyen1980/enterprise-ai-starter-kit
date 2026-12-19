import {
  Select as FluentSelect,
  Spinner,
  Tab,
  TabList,
  Table,
  TableBody,
  TableCell,
  TableHeader,
  TableHeaderCell,
  TableRow,
  Tag,
  mergeClasses,
} from '@fluentui/react-components';
import { Add20Regular, ArrowClockwise20Regular, Edit20Regular } from '@fluentui/react-icons';
import { useCallback, useEffect, useState } from 'react';
import { Button } from '../../../components/ui/Button';
import { CommandBar } from '../../../components/ui/CommandBar';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
import { useFlatTableStyles } from '../../../components/ui/flatTableStyles';
import { StatusBadge } from '../../../components/ui/StatusBadge';
import { StatusBanner } from '../../../components/ui/StatusBanner';
import { formatMoneyString } from '../../../lib/formatMoney';
import { formatUtcDateTime } from '../../../lib/formatUtcDate';
import { toProblemDetail, type ProblemDetailPayload } from '../../../lib/problemDetailMapper';
import { useAuth } from '../../auth/context/AuthProvider';
import { listCounterparties } from '../../referencedata/api/referenceDataApi';
import type { CounterpartyItem } from '../../referencedata/types';
import {
  listCounterpartyLimits,
  listLimitBreachEvents,
  listLimitUtilizations,
} from '../api/limitsApi';
import {
  LIMIT_TIER_LABELS,
  type CounterpartyLimitItem,
  type CounterpartyLimitPage,
  type LimitBreachEventPage,
  type LimitBreachType,
  type LimitStatus,
  type LimitUtilizationPage,
  type LimitUtilizationStatus,
} from '../types';
import { LimitConfigModal } from './LimitConfigModal';

type LimitsTab = 'limits' | 'utilizations' | 'breaches';

const EMPTY_LIMITS: CounterpartyLimitPage = {
  items: [],
  page: 0,
  size: 20,
  totalElements: 0,
  totalPages: 0,
};

const EMPTY_UTILS: LimitUtilizationPage = {
  items: [],
  page: 0,
  size: 20,
  totalElements: 0,
  totalPages: 0,
};

const EMPTY_BREACHES: LimitBreachEventPage = {
  items: [],
  page: 0,
  size: 20,
  totalElements: 0,
  totalPages: 0,
};

function breachTone(type: LimitBreachType): 'danger' | 'warning' | 'info' | 'neutral' {
  switch (type) {
    case 'EXCEEDED':
      return 'danger';
    case 'WARNING':
      return 'warning';
    case 'UNAVAILABLE':
      return 'danger';
    case 'OVERRIDE':
      return 'info';
  }
}

function utilizationTone(status: LimitUtilizationStatus): 'success' | 'info' | 'neutral' {
  switch (status) {
    case 'CONSUMED':
      return 'success';
    case 'RESERVED':
      return 'info';
    case 'RELEASED':
      return 'neutral';
  }
}

export function LimitsPanel() {
  const tableStyles = useFlatTableStyles();
  const { hasAuthority } = useAuth();
  const canUpdate = hasAuthority('LIMIT_UPDATE');
  const canReadRefData = hasAuthority('REF_DATA_READ');

  const [activeTab, setActiveTab] = useState<LimitsTab>('limits');
  const [limitsPage, setLimitsPage] = useState<CounterpartyLimitPage>(EMPTY_LIMITS);
  const [utilsPage, setUtilsPage] = useState<LimitUtilizationPage>(EMPTY_UTILS);
  const [breachesPage, setBreachesPage] = useState<LimitBreachEventPage>(EMPTY_BREACHES);
  const [counterparties, setCounterparties] = useState<CounterpartyItem[]>([]);

  const [statusFilter, setStatusFilter] = useState<LimitStatus | ''>('');
  const [utilStatusFilter, setUtilStatusFilter] = useState<LimitUtilizationStatus | ''>('');
  const [breachTypeFilter, setBreachTypeFilter] = useState<LimitBreachType | ''>('');

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<ProblemDetailPayload | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [modalOpen, setModalOpen] = useState(false);
  const [editingLimit, setEditingLimit] = useState<CounterpartyLimitItem | null>(null);

  const loadLimits = useCallback(
    async (page = 0) => {
      setLoading(true);
      setError(null);
      try {
        const data = await listCounterpartyLimits({ status: statusFilter, page, size: 20 });
        setLimitsPage(data);
      } catch (err) {
        setError(toProblemDetail(err, 'Failed to Load Limits', 'Could not retrieve counterparty limits.', '/api/v1/limits'));
      } finally {
        setLoading(false);
      }
    },
    [statusFilter],
  );

  const loadUtilizations = useCallback(
    async (page = 0) => {
      setLoading(true);
      setError(null);
      try {
        const data = await listLimitUtilizations({ status: utilStatusFilter, page, size: 20 });
        setUtilsPage(data);
      } catch (err) {
        setError(
          toProblemDetail(err, 'Failed to Load Utilizations', 'Could not retrieve limit utilizations.', '/api/v1/limits/utilizations'),
        );
      } finally {
        setLoading(false);
      }
    },
    [utilStatusFilter],
  );

  const loadBreaches = useCallback(
    async (page = 0) => {
      setLoading(true);
      setError(null);
      try {
        const data = await listLimitBreachEvents({ breachType: breachTypeFilter, page, size: 20 });
        setBreachesPage(data);
      } catch (err) {
        setError(
          toProblemDetail(err, 'Failed to Load Breach Events', 'Could not retrieve breach events.', '/api/v1/limits/breach-events'),
        );
      } finally {
        setLoading(false);
      }
    },
    [breachTypeFilter],
  );

  useEffect(() => {
    if (activeTab === 'limits') {
      void loadLimits(0);
    } else if (activeTab === 'utilizations') {
      void loadUtilizations(0);
    } else {
      void loadBreaches(0);
    }
  }, [activeTab, loadLimits, loadUtilizations, loadBreaches]);

  useEffect(() => {
    if (!canUpdate || !canReadRefData) return;
    void listCounterparties({ page: 0, size: 100, includeInactive: false })
      .then((res) => setCounterparties(res.items))
      .catch(() => {
        // Non-blocking: modal disables creation cleanly if counterparty lookup fails
      });
  }, [canUpdate, canReadRefData]);

  function handleSaved(saved: CounterpartyLimitItem) {
    setModalOpen(false);
    setEditingLimit(null);
    setNotice(
      `Saved credit limit for ${saved.counterpartyCode ?? saved.counterpartyId} (Tier ${saved.tier}, v${saved.version}).`,
    );
    void loadLimits(limitsPage.page);
  }

  const activeCount = limitsPage.items.filter((row) => row.status === 'ACTIVE').length;

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-start justify-between gap-3 border-b border-stroke pb-3">
        <div>
          <h1 className="text-xl font-semibold text-ink">Counterparty Credit Limits</h1>
          <p className="mt-0.5 text-sm text-ink-muted">
            Pre-trade VND credit limits, live deal-level utilization, and append-only breach audit events.
          </p>
        </div>
        {canUpdate && (
          <Button
            variant="primary"
            icon={<Add20Regular />}
            onClick={() => {
              setEditingLimit(null);
              setModalOpen(true);
            }}
          >
            New Credit Limit
          </Button>
        )}
      </div>

      <div className="grid grid-cols-2 divide-y border-b border-stroke bg-surface lg:grid-cols-3 lg:divide-x lg:divide-y-0">
        <div className="px-4 py-3">
          <div className="text-xs text-ink-muted">Configured Limits</div>
          <div className="mt-0.5 text-lg font-semibold tabular-nums text-ink">{limitsPage.totalElements}</div>
        </div>
        <div className="px-4 py-3">
          <div className="text-xs text-ink-muted">Active (Current Page)</div>
          <div className="mt-0.5 text-lg font-semibold tabular-nums text-ink">{activeCount}</div>
        </div>
        <div className="col-span-2 px-4 py-3 lg:col-span-1">
          <div className="text-xs text-ink-muted">Recorded Breach Events</div>
          <div className="mt-0.5 text-lg font-semibold tabular-nums text-ink">{breachesPage.totalElements}</div>
        </div>
      </div>

      {notice && (
        <StatusBanner tone="success" role="status">
          {notice}
        </StatusBanner>
      )}
      {error && <ErrorBanner problem={error} />}

      <TabList
        selectedValue={activeTab}
        onTabSelect={(_ev, data) => setActiveTab(data.value as LimitsTab)}
      >
        <Tab value="limits">Limits</Tab>
        <Tab value="utilizations">Utilizations</Tab>
        <Tab value="breaches">Breach Events</Tab>
      </TabList>

      {activeTab === 'limits' && (
        <div className="space-y-3">
          <CommandBar>
            <label htmlFor="limits-status-filter" className="sr-only">
              Filter limits by status
            </label>
            <FluentSelect
              id="limits-status-filter"
              size="small"
              value={statusFilter}
              onChange={(_ev, data) => setStatusFilter(data.value as LimitStatus | '')}
            >
              <option value="">All statuses</option>
              <option value="ACTIVE">ACTIVE</option>
              <option value="INACTIVE">INACTIVE</option>
            </FluentSelect>
            <Button
              variant="ghost"
              size="small"
              icon={<ArrowClockwise20Regular />}
              disabled={loading}
              onClick={() => void loadLimits(limitsPage.page)}
            >
              Refresh
            </Button>
          </CommandBar>

          {loading ? (
            <div role="status" className="flex items-center gap-2 py-8 text-sm text-ink-muted">
              <Spinner size="tiny" /> Loading credit limits...
            </div>
          ) : limitsPage.items.length === 0 ? (
            <StatusBanner tone="info">No counterparty credit limits match the current filter.</StatusBanner>
          ) : (
            <div className="w-full max-w-full overflow-x-auto pb-1">
              <Table size="small" className={mergeClasses(tableStyles.table, tableStyles.minW640)}>
                <TableHeader>
                  <TableRow>
                    <TableHeaderCell>Counterparty</TableHeaderCell>
                    <TableHeaderCell>Tier</TableHeaderCell>
                    <TableHeaderCell className="text-right">Limit (VND)</TableHeaderCell>
                    <TableHeaderCell className="text-right">Reserved</TableHeaderCell>
                    <TableHeaderCell className="text-right">Consumed</TableHeaderCell>
                    <TableHeaderCell className="text-right">Available</TableHeaderCell>
                    <TableHeaderCell className="text-right">Used %</TableHeaderCell>
                    <TableHeaderCell>Status</TableHeaderCell>
                    {canUpdate && <TableHeaderCell className="text-right">Actions</TableHeaderCell>}
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {limitsPage.items.map((row) => (
                    <TableRow key={row.limitId} className="hover:bg-surface-subtle">
                      <TableCell>
                        <div className="font-medium text-ink">{row.counterpartyCode ?? row.counterpartyId}</div>
                        {row.counterpartyLegalName && (
                          <div className="text-xs text-ink-muted">{row.counterpartyLegalName}</div>
                        )}
                      </TableCell>
                      <TableCell>
                        <Tag size="extra-small" appearance="outline">
                          T{row.tier} {LIMIT_TIER_LABELS[row.tier] ?? ''}
                        </Tag>
                      </TableCell>
                      <TableCell className="text-right tabular-nums">{formatMoneyString(row.limitAmountVnd)}</TableCell>
                      <TableCell className="text-right tabular-nums">{formatMoneyString(row.reservedAmountVnd)}</TableCell>
                      <TableCell className="text-right tabular-nums">{formatMoneyString(row.consumedAmountVnd)}</TableCell>
                      <TableCell className="text-right tabular-nums">{formatMoneyString(row.availableAmountVnd)}</TableCell>
                      <TableCell className="text-right tabular-nums">{row.utilizationPct}%</TableCell>
                      <TableCell>
                        <StatusBadge tone={row.status === 'ACTIVE' ? 'success' : 'neutral'}>
                          {row.status}
                        </StatusBadge>
                      </TableCell>
                      {canUpdate && (
                        <TableCell className="text-right">
                          <Button
                            variant="ghost"
                            size="small"
                            icon={<Edit20Regular />}
                            onClick={() => {
                              setEditingLimit(row);
                              setModalOpen(true);
                            }}
                          >
                            Edit
                          </Button>
                        </TableCell>
                      )}
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </div>
          )}
        </div>
      )}

      {activeTab === 'utilizations' && (
        <div className="space-y-3">
          <CommandBar>
            <label htmlFor="util-status-filter" className="sr-only">
              Filter utilizations by status
            </label>
            <FluentSelect
              id="util-status-filter"
              size="small"
              value={utilStatusFilter}
              onChange={(_ev, data) => setUtilStatusFilter(data.value as LimitUtilizationStatus | '')}
            >
              <option value="">All statuses</option>
              <option value="RESERVED">RESERVED</option>
              <option value="CONSUMED">CONSUMED</option>
              <option value="RELEASED">RELEASED</option>
            </FluentSelect>
            <Button
              variant="ghost"
              size="small"
              icon={<ArrowClockwise20Regular />}
              disabled={loading}
              onClick={() => void loadUtilizations(utilsPage.page)}
            >
              Refresh
            </Button>
          </CommandBar>

          {loading ? (
            <div role="status" className="flex items-center gap-2 py-8 text-sm text-ink-muted">
              <Spinner size="tiny" /> Loading utilizations...
            </div>
          ) : utilsPage.items.length === 0 ? (
            <StatusBanner tone="info">No limit utilizations recorded yet.</StatusBanner>
          ) : (
            <div className="w-full max-w-full overflow-x-auto pb-1">
              <Table size="small" className={mergeClasses(tableStyles.table, tableStyles.minW640)}>
                <TableHeader>
                  <TableRow>
                    <TableHeaderCell>Counterparty</TableHeaderCell>
                    <TableHeaderCell>Deal ID</TableHeaderCell>
                    <TableHeaderCell className="text-right">Reserved (VND)</TableHeaderCell>
                    <TableHeaderCell className="text-right">Consumed (VND)</TableHeaderCell>
                    <TableHeaderCell>Status</TableHeaderCell>
                    <TableHeaderCell className="text-right">Updated</TableHeaderCell>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {utilsPage.items.map((row) => (
                    <TableRow key={row.utilizationId} className="hover:bg-surface-subtle">
                      <TableCell>{row.counterpartyCode ?? row.counterpartyId}</TableCell>
                      <TableCell className="font-mono text-xs">{row.dealId}</TableCell>
                      <TableCell className="text-right tabular-nums">{formatMoneyString(row.reservedAmountVnd)}</TableCell>
                      <TableCell className="text-right tabular-nums">{formatMoneyString(row.consumedAmountVnd)}</TableCell>
                      <TableCell>
                        <StatusBadge tone={utilizationTone(row.status)}>{row.status}</StatusBadge>
                      </TableCell>
                      <TableCell className="text-right tabular-nums text-xs text-ink-muted">
                        {formatUtcDateTime(row.updatedAtUtc)}
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </div>
          )}
        </div>
      )}

      {activeTab === 'breaches' && (
        <div className="space-y-3">
          <CommandBar>
            <label htmlFor="breach-type-filter" className="sr-only">
              Filter breach events by type
            </label>
            <FluentSelect
              id="breach-type-filter"
              size="small"
              value={breachTypeFilter}
              onChange={(_ev, data) => setBreachTypeFilter(data.value as LimitBreachType | '')}
            >
              <option value="">All breach types</option>
              <option value="EXCEEDED">EXCEEDED</option>
              <option value="WARNING">WARNING</option>
              <option value="OVERRIDE">OVERRIDE</option>
              <option value="UNAVAILABLE">UNAVAILABLE</option>
            </FluentSelect>
            <Button
              variant="ghost"
              size="small"
              icon={<ArrowClockwise20Regular />}
              disabled={loading}
              onClick={() => void loadBreaches(breachesPage.page)}
            >
              Refresh
            </Button>
          </CommandBar>

          {loading ? (
            <div role="status" className="flex items-center gap-2 py-8 text-sm text-ink-muted">
              <Spinner size="tiny" /> Loading breach events...
            </div>
          ) : breachesPage.items.length === 0 ? (
            <StatusBanner tone="info">No limit breach events recorded.</StatusBanner>
          ) : (
            <div className="w-full max-w-full overflow-x-auto pb-1">
              <Table size="small" className={mergeClasses(tableStyles.table, tableStyles.minW640)}>
                <TableHeader>
                  <TableRow>
                    <TableHeaderCell>Occurred (UTC)</TableHeaderCell>
                    <TableHeaderCell>Counterparty</TableHeaderCell>
                    <TableHeaderCell>Type</TableHeaderCell>
                    <TableHeaderCell className="text-right">Requested (VND)</TableHeaderCell>
                    <TableHeaderCell className="text-right">Available (VND)</TableHeaderCell>
                    <TableHeaderCell className="text-right">Limit (VND)</TableHeaderCell>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {breachesPage.items.map((row) => (
                    <TableRow key={row.breachId} className="hover:bg-surface-subtle">
                      <TableCell className="tabular-nums text-xs text-ink-muted">
                        {formatUtcDateTime(row.occurredAtUtc)}
                      </TableCell>
                      <TableCell>{row.counterpartyCode ?? row.counterpartyId}</TableCell>
                      <TableCell>
                        <StatusBadge tone={breachTone(row.breachType)}>{row.breachType}</StatusBadge>
                      </TableCell>
                      <TableCell className="text-right tabular-nums">{formatMoneyString(row.requestedAmountVnd)}</TableCell>
                      <TableCell className="text-right tabular-nums">{formatMoneyString(row.availableLimitVnd)}</TableCell>
                      <TableCell className="text-right tabular-nums">{formatMoneyString(row.limitAmountVnd)}</TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </div>
          )}
        </div>
      )}

      {modalOpen && (
        <LimitConfigModal
          existingLimit={editingLimit}
          counterparties={counterparties}
          onSaved={handleSaved}
          onClose={() => {
            setModalOpen(false);
            setEditingLimit(null);
          }}
        />
      )}
    </div>
  );
}
