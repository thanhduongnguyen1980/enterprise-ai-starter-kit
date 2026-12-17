import {
  Spinner,
  Table,
  TableBody,
  TableCell,
  TableHeader,
  TableHeaderCell,
  TableRow,
} from '@fluentui/react-components';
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
        className="flex items-center justify-center gap-2.5 py-8 text-sm text-ink-muted"
      >
        <Spinner size="small" aria-hidden="true" />
        <span>Loading audit events...</span>
      </div>
    );
  }

  if (!auditPage || auditPage.items.length === 0) {
    return (
      <div className="border-y border-stroke py-8 text-center text-sm text-ink-muted">
        {emptyMessage}
      </div>
    );
  }

  return (
    <div className="space-y-4">
      <div className="w-full max-w-full overflow-x-auto">
        <Table size="small" aria-label="Audit events" className="min-w-full">
          <TableHeader>
            <TableRow>
              <TableHeaderCell className="text-right [&>*]:justify-end">
                Occurred (UTC)
              </TableHeaderCell>
              <TableHeaderCell>Action</TableHeaderCell>
              <TableHeaderCell>Outcome</TableHeaderCell>
              <TableHeaderCell>Actor</TableHeaderCell>
              <TableHeaderCell className="hidden md:table-cell">Trace ID</TableHeaderCell>
              <TableHeaderCell className="hidden md:table-cell">Redacted Diff</TableHeaderCell>
            </TableRow>
          </TableHeader>
          <TableBody>
            {auditPage.items.map((ev) => (
              <TableRow key={ev.eventId}>
                <TableCell className="whitespace-nowrap py-1.5 text-right font-mono text-xs tabular-nums text-ink-secondary">
                  {formatUtcDateTime(ev.occurredAtUtc)}
                </TableCell>
                <TableCell className="font-mono text-xs font-semibold text-ink">
                  {ev.action}
                </TableCell>
                <TableCell>
                  <StatusBadge tone={ev.outcome === 'SUCCESS' ? 'success' : 'danger'}>
                    {ev.outcome}
                  </StatusBadge>
                </TableCell>
                <TableCell className="font-mono text-xs text-ink-muted">
                  <div>{ev.actorRole}</div>
                  <div className="text-[11px] text-ink-subtle">{ev.actorId.slice(0, 8)}...</div>
                </TableCell>
                <TableCell className="hidden font-mono text-xs text-ink-muted md:table-cell">
                  {ev.traceId.slice(0, 12)}...
                </TableCell>
                <TableCell className="hidden max-w-xs font-mono text-[11px] text-ink-secondary md:table-cell">
                  <div className="truncate" title={JSON.stringify(ev.redactedDiff)}>
                    {JSON.stringify(ev.redactedDiff)}
                  </div>
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      </div>

      <div className="flex flex-wrap items-center justify-between gap-2 border-t border-stroke pt-3 text-xs text-ink-muted">
        <span className="tabular-nums">
          Page {auditPage.page + 1} of {Math.max(1, auditPage.totalPages)} (
          {auditPage.totalElements} events)
        </span>
        <div className="flex gap-2">
          <Button
            variant="secondary"
            size="small"
            icon={<ChevronLeft20Regular />}
            disabled={page <= 0 || loading}
            onClick={() => setPage((p) => Math.max(0, p - 1))}
          >
            Previous
          </Button>
          <Button
            variant="secondary"
            size="small"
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
