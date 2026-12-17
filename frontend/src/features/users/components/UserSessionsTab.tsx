import {
  Spinner,
  Table,
  TableBody,
  TableCell,
  TableHeader,
  TableHeaderCell,
  TableRow,
  mergeClasses,
} from '@fluentui/react-components';
import { SignOut20Regular } from '@fluentui/react-icons';
import { useCallback, useEffect, useState } from 'react';
import { Button } from '../../../components/ui/Button';
import { useFlatTableStyles } from '../../../components/ui/flatTableStyles';
import { formatUtcDateTime } from '../../../lib/formatUtcDate';
import { toProblemDetail, type ProblemDetailPayload } from '../../../lib/problemDetailMapper';
import { revokeSessionApi } from '../../auth/api/authApi';
import { listTargetUserSessionsApi } from '../api/usersApi';
import type { UserSession } from '../types';

export interface UserSessionsTabProps {
  userId: string;
  canRevokeSessions: boolean;
  busy: boolean;
  onBusyChange: (busy: boolean) => void;
  onError: (problem: ProblemDetailPayload | null) => void;
  onSessionRevoked: () => Promise<void>;
}

export function UserSessionsTab({
  userId,
  canRevokeSessions,
  busy,
  onBusyChange,
  onError,
  onSessionRevoked,
}: UserSessionsTabProps) {
  const tableStyles = useFlatTableStyles();
  const [sessions, setSessions] = useState<UserSession[]>([]);
  const [loading, setLoading] = useState(true);

  const loadSessions = useCallback(async () => {
    setLoading(true);
    onError(null);
    try {
      setSessions(await listTargetUserSessionsApi(userId));
    } catch (err) {
      onError(
        toProblemDetail(
          err,
          'Unable to Load User Sessions',
          'Could not retrieve active sessions for this user.',
          `/api/v1/users/${userId}/sessions`,
        ),
      );
    } finally {
      setLoading(false);
    }
  }, [onError, userId]);

  useEffect(() => {
    void loadSessions();
  }, [loadSessions]);

  async function handleRevoke(sessionId: string) {
    onError(null);
    onBusyChange(true);
    try {
      await revokeSessionApi(sessionId);
      await loadSessions();
      await onSessionRevoked();
    } catch (err) {
      onError(
        toProblemDetail(
          err,
          'Session Revocation Failed',
          'Could not revoke the selected session. Verify connectivity and try again.',
          `/api/v1/auth/sessions/${sessionId}`,
        ),
      );
    } finally {
      onBusyChange(false);
    }
  }

  if (loading) {
    return (
      <div
        role="status"
        className="flex items-center justify-center gap-2.5 py-8 text-sm text-ink-muted"
      >
        <Spinner size="small" aria-hidden="true" />
        <span>Loading active sessions...</span>
      </div>
    );
  }

  if (sessions.length === 0) {
    return (
      <div className="border-y border-stroke py-8 text-center text-sm text-ink-muted">
        No active sessions for this user.
      </div>
    );
  }

  return (
    <div className="w-full max-w-full overflow-x-auto pb-1">
      <Table
        size="small"
        aria-label="User active sessions"
        className={mergeClasses(tableStyles.table, tableStyles.minW520)}
      >
        <TableHeader>
          <TableRow>
            <TableHeaderCell className={mergeClasses(tableStyles.headerCell, 'min-w-[200px]')}>
              Session
            </TableHeaderCell>
            <TableHeaderCell
              className={mergeClasses(
                tableStyles.headerCell,
                tableStyles.headerCellRight,
                'min-w-[165px]',
              )}
            >
              Issued (UTC)
            </TableHeaderCell>
            <TableHeaderCell
              className={mergeClasses(
                tableStyles.headerCell,
                tableStyles.headerCellRight,
                'hidden min-w-[165px] md:table-cell',
              )}
            >
              Expires (UTC)
            </TableHeaderCell>
            <TableHeaderCell
              className={mergeClasses(tableStyles.headerCell, 'hidden min-w-[120px] md:table-cell')}
            >
              Client IP
            </TableHeaderCell>
            {canRevokeSessions && (
              <TableHeaderCell
                className={mergeClasses(
                  tableStyles.headerCell,
                  tableStyles.headerCellRight,
                  'min-w-[105px]',
                )}
              >
                Action
              </TableHeaderCell>
            )}
          </TableRow>
        </TableHeader>
        <TableBody>
          {sessions.map((session) => (
            <TableRow key={session.sessionId}>
              <TableCell className={mergeClasses(tableStyles.cell, 'min-w-[200px] max-w-[260px]')}>
                <div className="min-w-0 space-y-0.5">
                  <code className="break-all font-mono text-xs text-ink">
                    {session.sessionId.slice(0, 8)}...
                  </code>
                  {session.userAgentSummary && (
                    <div
                      className="break-words text-xs text-ink-muted"
                      title={session.userAgentSummary}
                    >
                      {session.userAgentSummary}
                    </div>
                  )}
                </div>
              </TableCell>
              <TableCell
                className={mergeClasses(
                  tableStyles.cell,
                  'min-w-[165px] whitespace-nowrap text-right font-mono text-xs tabular-nums text-ink-secondary',
                )}
              >
                {formatUtcDateTime(session.issuedAtUtc)}
              </TableCell>
              <TableCell
                className={mergeClasses(
                  tableStyles.cell,
                  'hidden min-w-[165px] whitespace-nowrap text-right font-mono text-xs tabular-nums text-ink-secondary md:table-cell',
                )}
              >
                {formatUtcDateTime(session.expiresAtUtc)}
              </TableCell>
              <TableCell
                className={mergeClasses(
                  tableStyles.cell,
                  'hidden min-w-[120px] break-all font-mono text-xs text-ink-muted md:table-cell',
                )}
              >
                {session.clientIpMasked ?? '—'}
              </TableCell>
              {canRevokeSessions && (
                <TableCell
                  className={mergeClasses(
                    tableStyles.cell,
                    'min-w-[105px] whitespace-nowrap text-right',
                  )}
                >
                  <Button
                    variant="ghost"
                    size="small"
                    icon={<SignOut20Regular />}
                    disabled={busy}
                    onClick={() => void handleRevoke(session.sessionId)}
                  >
                    Revoke
                  </Button>
                </TableCell>
              )}
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </div>
  );
}
