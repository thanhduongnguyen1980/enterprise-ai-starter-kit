import { Spinner } from '@fluentui/react-components';
import {
  ArrowClockwise20Regular,
  Info20Regular,
  SignOut20Regular,
} from '@fluentui/react-icons';
import { useState } from 'react';
import { Button } from '../../../components/ui/Button';
import { CommandBar } from '../../../components/ui/CommandBar';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
import { PageHeader } from '../../../components/ui/PageHeader';
import { StatusBadge } from '../../../components/ui/StatusBadge';
import { formatUtcDateTime } from '../../../lib/formatUtcDate';
import { toProblemDetail } from '../../../lib/problemDetailMapper';
import { revokeSessionApi } from '../api/authApi';
import { useSessions } from '../api/useSessions';
import { useAuth } from '../context/AuthProvider';
import type { UserSession } from '../types';

export function SessionPanel() {
  const { user, clearSession, logoutAll, refreshProfile } = useAuth();
  const {
    sessions,
    loading: loadingSessions,
    error: sessionsError,
    setError: setSessionsError,
    reload: loadSessions,
  } = useSessions();
  const [busyAction, setBusyAction] = useState<string | null>(null);

  async function handleRefreshProfile() {
    setBusyAction('profile');
    setSessionsError(null);
    try {
      await refreshProfile();
    } catch (error) {
      setSessionsError(
        toProblemDetail(
          error,
          'Profile Refresh Failed',
          'Unable to refresh user profile from the server.',
          '/api/v1/auth/me',
        ),
      );
    } finally {
      setBusyAction(null);
    }
  }

  async function handleRevokeSession(session: UserSession) {
    setBusyAction(`revoke-${session.sessionId}`);
    setSessionsError(null);
    try {
      await revokeSessionApi(session.sessionId);
      if (session.current) {
        clearSession('Your current session was revoked. Please sign in again.');
        return;
      }
      await loadSessions();
    } catch (error) {
      setSessionsError(
        toProblemDetail(
          error,
          'Session Revocation Failed',
          'Could not revoke the selected session. Please try again.',
          `/api/v1/auth/sessions/${session.sessionId}`,
        ),
      );
    } finally {
      setBusyAction(null);
    }
  }

  async function handleLogoutAll() {
    setBusyAction('logout-all');
    try {
      await logoutAll();
    } finally {
      setBusyAction(null);
    }
  }

  if (!user) {
    return null;
  }

  return (
    <div className="space-y-6">
      <section>
        <PageHeader
          title={user.fullName}
          subtitle={
            <span className="inline-flex flex-wrap items-center gap-x-2">
              <span className="font-semibold text-blue-700">Authenticated Principal</span>
              <span aria-hidden="true">·</span>
              <span>
                Username: <code className="font-mono text-slate-800">{user.username}</code>
              </span>
            </span>
          }
          actions={
            <>
              <Button
                variant="secondary"
                icon={<ArrowClockwise20Regular />}
                onClick={handleRefreshProfile}
                disabled={busyAction !== null}
              >
                {busyAction === 'profile' ? 'Refreshing...' : 'Refresh Profile'}
              </Button>
              <Button
                variant="danger"
                icon={<SignOut20Regular />}
                onClick={handleLogoutAll}
                disabled={busyAction !== null}
              >
                {busyAction === 'logout-all' ? 'Signing out...' : 'Sign Out All Devices'}
              </Button>
            </>
          }
        />

        <div className="grid grid-cols-1 divide-y divide-slate-200 border-b border-slate-200 bg-white md:grid-cols-2 md:divide-x md:divide-y-0">
          <div className="py-4 md:pr-6">
            <h2 className="text-xs font-semibold uppercase tracking-wider text-slate-600">
              Assigned Roles
            </h2>
            <div className="mt-2 flex flex-wrap gap-1.5">
              {user.roles.map((role) => (
                <StatusBadge key={role} tone="info">
                  {role}
                </StatusBadge>
              ))}
            </div>
          </div>

          <div className="py-4 md:pl-6">
            <h2 className="text-xs font-semibold uppercase tracking-wider text-slate-600">
              Desk Scope (Anti-IDOR)
            </h2>
            <div className="mt-2 flex flex-wrap gap-1.5">
              {user.desks.length > 0 ? (
                user.desks.map((desk) => (
                  <StatusBadge key={desk.deskId} tone="success">
                    {desk.code} — {desk.name}
                  </StatusBadge>
                ))
              ) : (
                <span className="text-sm text-slate-600">
                  Global / Administrative scope (no single desk binding)
                </span>
              )}
            </div>
          </div>
        </div>
      </section>

      <section>
        <div className="pb-2">
          <h2 className="text-base font-semibold text-slate-900">Active Sessions</h2>
          <p className="text-sm text-slate-600">
            Rotating HttpOnly refresh sessions tracked in PostgreSQL.
          </p>
        </div>

        <CommandBar className="px-0">
          <Button
            variant="ghost"
            icon={<ArrowClockwise20Regular />}
            onClick={() => void loadSessions()}
            disabled={loadingSessions || busyAction !== null}
          >
            Reload Sessions
          </Button>
        </CommandBar>

        {sessionsError && (
          <div className="mt-4">
            <ErrorBanner problem={sessionsError} />
          </div>
        )}

        <div className="mt-2">
          {loadingSessions ? (
            <div
              role="status"
              className="flex items-center justify-center gap-2.5 py-8 text-sm text-slate-600"
            >
              <Spinner size="small" aria-hidden="true" />
              <span>Loading active sessions...</span>
            </div>
          ) : sessions.length === 0 ? (
            <div className="border-b border-slate-200 py-8 text-center text-sm text-slate-600">
              No active sessions found.
            </div>
          ) : (
            <div className="w-full overflow-x-auto">
              <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
                <thead className="border-b border-slate-200 bg-white text-xs font-semibold uppercase tracking-wider text-slate-600">
                  <tr>
                    <th scope="col" className="py-2.5 pr-4">
                      Session
                    </th>
                    <th scope="col" className="px-4 py-2.5 text-right">
                      Issued (UTC)
                    </th>
                    <th scope="col" className="hidden px-4 py-2.5 text-right md:table-cell">
                      Expires (UTC)
                    </th>
                    <th scope="col" className="hidden px-4 py-2.5 md:table-cell">
                      Client IP
                    </th>
                    <th scope="col" className="py-2.5 pl-4 text-right">
                      Action
                    </th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-200 text-slate-800">
                  {sessions.map((session) => (
                    <tr key={session.sessionId} className="h-10 hover:bg-slate-50">
                      <td className="py-2 pr-4">
                        <div className="flex items-center gap-2">
                          <code className="font-mono text-xs text-slate-700">
                            {session.sessionId.slice(0, 8)}...
                          </code>
                          {session.current && <StatusBadge tone="success">Current</StatusBadge>}
                        </div>
                        {session.userAgentSummary && (
                          <div className="mt-0.5 max-w-xs truncate text-xs text-slate-600">
                            {session.userAgentSummary}
                          </div>
                        )}
                      </td>
                      <td className="whitespace-nowrap px-4 py-2 text-right font-mono text-xs tabular-nums text-slate-700">
                        {formatUtcDateTime(session.issuedAtUtc)}
                      </td>
                      <td className="hidden whitespace-nowrap px-4 py-2 text-right font-mono text-xs tabular-nums text-slate-700 md:table-cell">
                        {formatUtcDateTime(session.expiresAtUtc)}
                      </td>
                      <td className="hidden px-4 py-2 font-mono text-xs text-slate-600 md:table-cell">
                        {session.clientIpMasked ?? '—'}
                      </td>
                      <td className="py-2 pl-4 text-right">
                        <Button
                          variant="secondary"
                          icon={<SignOut20Regular />}
                          disabled={busyAction !== null}
                          onClick={() => void handleRevokeSession(session)}
                        >
                          {busyAction === `revoke-${session.sessionId}` ? 'Revoking...' : 'Revoke'}
                        </Button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      </section>

      <section className="flex items-start gap-2.5 border-t border-slate-200 bg-slate-50 px-4 py-3 text-sm text-slate-600">
        <Info20Regular aria-hidden="true" className="mt-0.5 shrink-0 text-blue-700" />
        <div>
          <span className="font-semibold text-slate-900">Phase 1 Security Milestone Active:</span>{' '}
          FX Spot deal capture, Maker-Checker approval, and blotter workflows are scheduled for the
          next delivery phase and are intentionally not enabled yet.
        </div>
      </section>
    </div>
  );
}
