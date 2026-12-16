import { Spinner } from '@fluentui/react-components';
import { SignOut20Regular } from '@fluentui/react-icons';
import { useCallback, useEffect, useState } from 'react';
import { Button } from '../../../components/ui/Button';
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
        className="flex items-center justify-center gap-2.5 py-8 text-sm text-slate-600"
      >
        <Spinner size="small" aria-hidden="true" />
        <span>Loading active sessions...</span>
      </div>
    );
  }

  if (sessions.length === 0) {
    return (
      <div className="border-y border-slate-200 py-8 text-center text-sm text-slate-600">
        No active sessions for this user.
      </div>
    );
  }

  return (
    <div className="w-full overflow-x-auto">
      <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
        <thead className="border-b border-slate-200 bg-white text-xs font-semibold uppercase tracking-wider text-slate-600">
          <tr>
            <th scope="col" className="py-2.5 pr-4">
              Session
            </th>
            <th scope="col" className="px-3 py-2.5 text-right">
              Issued (UTC)
            </th>
            <th scope="col" className="hidden px-3 py-2.5 text-right md:table-cell">
              Expires (UTC)
            </th>
            <th scope="col" className="hidden px-3 py-2.5 md:table-cell">
              Client IP
            </th>
            {canRevokeSessions && (
              <th scope="col" className="py-2.5 pl-3 text-right">
                Action
              </th>
            )}
          </tr>
        </thead>
        <tbody className="divide-y divide-slate-200 text-slate-800">
          {sessions.map((session) => (
            <tr key={session.sessionId} className="h-10 hover:bg-slate-50">
              <td className="py-2 pr-4">
                <code className="font-mono text-xs text-slate-700">
                  {session.sessionId.slice(0, 8)}...
                </code>
                {session.userAgentSummary && (
                  <div className="max-w-xs truncate text-xs text-slate-600">
                    {session.userAgentSummary}
                  </div>
                )}
              </td>
              <td className="whitespace-nowrap px-3 py-2 text-right font-mono text-xs tabular-nums text-slate-700">
                {formatUtcDateTime(session.issuedAtUtc)}
              </td>
              <td className="hidden whitespace-nowrap px-3 py-2 text-right font-mono text-xs tabular-nums text-slate-700 md:table-cell">
                {formatUtcDateTime(session.expiresAtUtc)}
              </td>
              <td className="hidden px-3 py-2 font-mono text-xs text-slate-600 md:table-cell">
                {session.clientIpMasked ?? '—'}
              </td>
              {canRevokeSessions && (
                <td className="py-2 pl-3 text-right">
                  <Button
                    variant="secondary"
                    icon={<SignOut20Regular />}
                    disabled={busy}
                    onClick={() => void handleRevoke(session.sessionId)}
                  >
                    Revoke
                  </Button>
                </td>
              )}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
