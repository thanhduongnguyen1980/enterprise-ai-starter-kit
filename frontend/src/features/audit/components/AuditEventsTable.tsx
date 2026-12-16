import { Spinner } from '@fluentui/react-components';
import { ChevronLeft20Regular, ChevronRight20Regular } from '@fluentui/react-icons';
import { Button } from '../../../components/ui/Button';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
import { StatusBadge } from '../../../components/ui/StatusBadge';
import { formatUtcDateTime } from '../../../lib/formatUtcDate';
import { useAuditEvents } from '../api/useAuditEvents';

export interface AuditEventsTableProps {
  resourceType: string;
  resourceId: string;
  pageSize?: number;
  emptyMessage?: string;
}

export function AuditEventsTable({
  resourceType,
  resourceId,
  pageSize = 15,
  emptyMessage = 'No administrative audit events recorded for this user yet.',
}: AuditEventsTableProps) {
  const { auditPage, page, setPage, loading, error } = useAuditEvents({
    resourceType,
    resourceId,
    pageSize,
    enabled: true,
  });

  if (error) {
    return <ErrorBanner problem={error} />;
  }

  if (loading) {
    return (
      <div
        role="status"
        className="flex items-center justify-center gap-2.5 py-8 text-sm text-slate-600"
      >
        <Spinner size="small" aria-hidden="true" />
        <span>Loading audit events...</span>
      </div>
    );
  }

  if (!auditPage || auditPage.items.length === 0) {
    return (
      <div className="border-y border-slate-200 py-8 text-center text-sm text-slate-600">
        {emptyMessage}
      </div>
    );
  }

  return (
    <div className="space-y-4">
      <div className="w-full overflow-x-auto">
        <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
          <thead className="border-b border-slate-200 bg-white text-xs font-semibold uppercase tracking-wider text-slate-600">
            <tr>
              <th scope="col" className="py-2.5 pr-3 text-right">
                Occurred (UTC)
              </th>
              <th scope="col" className="px-3 py-2.5">
                Action
              </th>
              <th scope="col" className="px-3 py-2.5">
                Outcome
              </th>
              <th scope="col" className="px-3 py-2.5">
                Actor
              </th>
              <th scope="col" className="hidden px-3 py-2.5 md:table-cell">
                Trace ID
              </th>
              <th scope="col" className="hidden py-2.5 pl-3 md:table-cell">
                Redacted Diff
              </th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-200 text-slate-800">
            {auditPage.items.map((ev) => (
              <tr key={ev.eventId} className="h-10 hover:bg-slate-50">
                <td className="whitespace-nowrap py-2 pr-3 text-right font-mono text-xs tabular-nums text-slate-700">
                  {formatUtcDateTime(ev.occurredAtUtc)}
                </td>
                <td className="px-3 py-2 font-mono text-xs font-semibold text-slate-900">
                  {ev.action}
                </td>
                <td className="px-3 py-2">
                  <StatusBadge tone={ev.outcome === 'SUCCESS' ? 'success' : 'danger'}>
                    {ev.outcome}
                  </StatusBadge>
                </td>
                <td className="px-3 py-2 font-mono text-xs text-slate-600">
                  {ev.actorRole}
                  <div className="text-[11px] text-slate-400">{ev.actorId.slice(0, 8)}...</div>
                </td>
                <td className="hidden px-3 py-2 font-mono text-xs text-slate-600 md:table-cell">
                  {ev.traceId.slice(0, 12)}...
                </td>
                <td className="hidden max-w-xs py-2 pl-3 font-mono text-[11px] text-slate-700 md:table-cell">
                  <div className="truncate" title={JSON.stringify(ev.redactedDiff)}>
                    {JSON.stringify(ev.redactedDiff)}
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="flex items-center justify-between border-t border-slate-200 pt-3 text-xs text-slate-600">
        <span className="tabular-nums">
          Page {auditPage.page + 1} of {Math.max(1, auditPage.totalPages)} (
          {auditPage.totalElements} events)
        </span>
        <div className="flex gap-2">
          <Button
            variant="secondary"
            icon={<ChevronLeft20Regular />}
            disabled={page <= 0 || loading}
            onClick={() => setPage((p) => Math.max(0, p - 1))}
          >
            Previous
          </Button>
          <Button
            variant="secondary"
            icon={<ChevronRight20Regular />}
            disabled={page + 1 >= auditPage.totalPages || loading}
            onClick={() => setPage((p) => p + 1)}
          >
            Next
          </Button>
        </div>
      </div>
    </div>
  );
}
