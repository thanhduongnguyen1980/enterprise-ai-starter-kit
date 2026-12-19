import {
  Button as FluentButton,
  CounterBadge,
  Popover,
  PopoverSurface,
  PopoverTrigger,
  Spinner,
  Tag,
} from '@fluentui/react-components';
import { Alert20Regular, ArrowClockwise16Regular, ArrowRight16Regular } from '@fluentui/react-icons';
import { useState } from 'react';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
import { formatMoneyString } from '../../../lib/formatMoney';
import { usePendingApprovals } from '../api/usePendingApprovals';

export interface PendingApprovalsBellProps {
  enabled: boolean;
  onNavigatePendingQueue: () => void;
  pollIntervalMs?: number;
}

const PREVIEW_LIMIT = 5;
const BADGE_OVERFLOW_COUNT = 99;

function formatPendingTimestamp(iso: string): string {
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) {
    return iso;
  }
  return date.toLocaleString(undefined, {
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export function PendingApprovalsBell({
  enabled,
  onNavigatePendingQueue,
  pollIntervalMs,
}: PendingApprovalsBellProps) {
  const [open, setOpen] = useState(false);
  const { pendingCount, items, loading, error, refresh } = usePendingApprovals({
    enabled,
    limit: PREVIEW_LIMIT,
    pollIntervalMs,
  });

  if (!enabled) {
    return null;
  }

  const badgeLabel =
    pendingCount > BADGE_OVERFLOW_COUNT
      ? `${BADGE_OVERFLOW_COUNT}+`
      : String(pendingCount);

  const ariaLabel =
    pendingCount > 0
      ? `Pending approvals (${badgeLabel} awaiting review)`
      : 'Pending approvals (none awaiting review)';

  function handleOpenChange(nextOpen: boolean) {
    setOpen(nextOpen);
    if (nextOpen && !loading) {
      void refresh({ background: true });
    }
  }

  function handleOpenQueue() {
    setOpen(false);
    onNavigatePendingQueue();
  }

  return (
    <Popover
      open={open}
      onOpenChange={(_event, data) => handleOpenChange(data.open)}
      positioning="below-end"
    >
      <PopoverTrigger disableButtonEnhancement>
        <span className="relative inline-flex shrink-0">
          <FluentButton
            appearance="subtle"
            size="small"
            icon={<Alert20Regular />}
            aria-label={ariaLabel}
          />
          {pendingCount > 0 && (
            <span
              aria-hidden="true"
              className="pointer-events-none absolute -right-1 -top-1 inline-flex"
            >
              <CounterBadge
                count={pendingCount}
                overflowCount={BADGE_OVERFLOW_COUNT}
                color="danger"
                size="small"
              />
            </span>
          )}
        </span>
      </PopoverTrigger>

      <PopoverSurface className="w-[340px] max-w-[92vw] border border-stroke bg-surface p-0">
        <div className="flex items-center justify-between border-b border-stroke bg-surface-subtle px-3 py-2">
          <div className="flex items-center gap-2">
            <span className="text-xs font-semibold text-ink">Pending 4-Eyes Approvals</span>
            {pendingCount > 0 && (
              <Tag size="extra-small" appearance="outline">
                {badgeLabel}
              </Tag>
            )}
          </div>
          <FluentButton
            appearance="subtle"
            size="small"
            icon={<ArrowClockwise16Regular />}
            aria-label="Refresh pending approvals"
            disabled={loading}
            onClick={() => void refresh()}
          />
        </div>

        <div className="max-h-80 overflow-y-auto">
          {loading && (
            <div
              role="status"
              className="flex items-center justify-center gap-2 px-3 py-6 text-xs text-ink-muted"
            >
              <Spinner size="tiny" />
              <span>Loading pending approvals...</span>
            </div>
          )}

          {!loading && error && (
            <div className="p-3">
              <ErrorBanner problem={error} />
              <div className="mt-2 flex justify-end">
                <FluentButton size="small" appearance="secondary" onClick={() => void refresh()}>
                  Retry
                </FluentButton>
              </div>
            </div>
          )}

          {!loading && !error && items.length === 0 && (
            <div className="px-3 py-6 text-center text-xs text-ink-muted">
              No pending approvals waiting for your 4-eyes review.
            </div>
          )}

          {!loading && !error && items.length > 0 && (
            <ul className="divide-y divide-stroke" aria-label="Pending approval preview">
              {items.map((deal) => (
                <li key={deal.dealId}>
                  <FluentButton
                    appearance="subtle"
                    onClick={handleOpenQueue}
                    className="w-full justify-start rounded-none px-3 py-2 text-left font-normal"
                  >
                    <div className="flex w-full min-w-0 flex-col gap-0.5">
                      <div className="flex items-center justify-between gap-2">
                        <span className="truncate font-mono text-xs font-semibold text-ink">
                          {deal.dealRef}
                        </span>
                        <span className="shrink-0 text-[11px] tabular-nums text-ink-muted">
                          {formatPendingTimestamp(deal.createdAtUtc)}
                        </span>
                      </div>
                      <div className="flex items-center justify-between gap-2 text-xs text-ink-secondary">
                        <span className="truncate">
                          {deal.direction} {deal.currencyPair} ·{' '}
                          <span className="tabular-nums">
                            {formatMoneyString(deal.baseAmount)} {deal.baseCurrency}
                          </span>
                        </span>
                        <Tag size="extra-small" appearance="outline">
                          {deal.deskCode}
                        </Tag>
                      </div>
                    </div>
                  </FluentButton>
                </li>
              ))}
            </ul>
          )}
        </div>

        <div className="flex items-center justify-between border-t border-stroke bg-surface-subtle px-3 py-2">
          <span className="text-[11px] text-ink-muted">
            {pendingCount > items.length
              ? `Showing ${items.length} of ${badgeLabel}`
              : 'Actionable in your desk'}
          </span>
          <FluentButton
            appearance="transparent"
            size="small"
            icon={<ArrowRight16Regular />}
            iconPosition="after"
            onClick={handleOpenQueue}
          >
            View pending queue
          </FluentButton>
        </div>
      </PopoverSurface>
    </Popover>
  );
}
