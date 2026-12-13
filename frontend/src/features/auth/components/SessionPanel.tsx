import { useCallback, useEffect, useState } from 'react';
import { Button } from '../../../components/ui/Button';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
import { formatUtcDateTime } from '../../../lib/formatUtcDate';
import { ApiProblemError, type ProblemDetailPayload } from '../../../lib/problemDetailMapper';
import { listSessionsApi, revokeSessionApi } from '../api/authApi';
import { useAuth } from '../context/AuthProvider';
import type { UserSession } from '../types';

export function SessionPanel() {
  const { user, logout, logoutAll, refreshProfile } = useAuth();
  const [sessions, setSessions] = useState<UserSession[]>([]);
  const [loadingSessions, setLoadingSessions] = useState(true);
  const [sessionsError, setSessionsError] = useState<ProblemDetailPayload | null>(null);
  const [busyAction, setBusyAction] = useState<string | null>(null);

  const loadSessions = useCallback(async () => {
    setLoadingSessions(true);
    setSessionsError(null);
    try {
      const data = await listSessionsApi();
      setSessions(data);
    } catch (error) {
      if (error instanceof ApiProblemError) {
        setSessionsError(error.problem);
      } else {
        setSessionsError({
          type: 'https://errors.enterprise.internal/network-error',
          title: 'Unable to Load Sessions',
          status: 0,
          detail: 'Could not fetch active sessions.',
          instance: '/api/v1/auth/sessions',
          errorCode: 'NETWORK_ERROR',
          traceId: 'client-network',
          errors: [],
        });
      }
    } finally {
      setLoadingSessions(false);
    }
  }, []);

  useEffect(() => {
    void loadSessions();
  }, [loadSessions]);

  async function handleRefreshProfile() {
    setBusyAction('profile');
    setSessionsError(null);
    try {
      await refreshProfile();
    } catch (error) {
      if (error instanceof ApiProblemError) {
        setSessionsError(error.problem);
      }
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
        await logout();
        return;
      }
      await loadSessions();
    } catch (error) {
      if (error instanceof ApiProblemError) {
        setSessionsError(error.problem);
      }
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
      <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
          <div>
            <p className="text-xs font-semibold uppercase tracking-wider text-blue-700">
              Authenticated Principal
            </p>
            <h2 className="mt-1 text-xl font-bold text-slate-900">{user.fullName}</h2>
            <p className="text-sm text-slate-600">
              Username: <code className="font-mono text-slate-800">{user.username}</code>
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <Button
              variant="secondary"
              onClick={handleRefreshProfile}
              disabled={busyAction !== null}
            >
              {busyAction === 'profile' ? 'Refreshing...' : 'Refresh Profile'}
            </Button>
            <Button
              variant="danger"
              onClick={handleLogoutAll}
              disabled={busyAction !== null}
            >
              {busyAction === 'logout-all' ? 'Signing out...' : 'Sign Out All Devices'}
            </Button>
          </div>
        </div>

        <div className="mt-6 grid gap-4 border-t border-slate-100 pt-5 sm:grid-cols-2">
          <div>
            <h3 className="text-xs font-semibold uppercase tracking-wider text-slate-500">
              Assigned Roles
            </h3>
            <div className="mt-2 flex flex-wrap gap-2">
              {user.roles.map((role) => (
                <span
                  key={role}
                  className="inline-flex items-center rounded-md bg-blue-50 px-2.5 py-1 text-xs font-semibold text-blue-800 ring-1 ring-inset ring-blue-200"
                >
                  {role}
                </span>
              ))}
            </div>
          </div>

          <div>
            <h3 className="text-xs font-semibold uppercase tracking-wider text-slate-500">
              Desk Scope (Anti-IDOR)
            </h3>
            <div className="mt-2 flex flex-wrap gap-2">
              {user.desks.length > 0 ? (
                user.desks.map((desk) => (
                  <span
                    key={desk.deskId}
                    className="inline-flex items-center rounded-md bg-emerald-50 px-2.5 py-1 text-xs font-semibold text-emerald-800 ring-1 ring-inset ring-emerald-200"
                  >
                    {desk.code} — {desk.name}
                  </span>
                ))
              ) : (
                <span className="text-sm text-slate-500">
                  Global / Administrative scope (no single desk binding)
                </span>
              )}
            </div>
          </div>
        </div>
      </section>

      <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <h2 className="text-lg font-semibold text-slate-900">Active Sessions</h2>
            <p className="text-sm text-slate-600">
              Rotating HttpOnly refresh sessions tracked in PostgreSQL.
            </p>
          </div>
          <Button
            variant="secondary"
            onClick={() => void loadSessions()}
            disabled={loadingSessions || busyAction !== null}
          >
            Reload Sessions
          </Button>
        </div>

        {sessionsError && (
          <div className="mt-4">
            <ErrorBanner problem={sessionsError} />
          </div>
        )}

        <div className="mt-4">
          {loadingSessions ? (
            <div role="status" className="py-8 text-center text-sm text-slate-500">
              Loading active sessions...
            </div>
          ) : sessions.length === 0 ? (
            <div className="rounded-lg border border-dashed border-slate-200 py-8 text-center text-sm text-slate-500">
              No active sessions found.
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
                <thead>
                  <tr className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                    <th className="py-2.5 pr-4">Session</th>
                    <th className="px-4 py-2.5">Issued (UTC)</th>
                    <th className="px-4 py-2.5">Expires (UTC)</th>
                    <th className="px-4 py-2.5">Client IP</th>
                    <th className="py-2.5 pl-4 text-right">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {sessions.map((session) => (
                    <tr key={session.sessionId}>
                      <td className="py-3 pr-4">
                        <div className="flex items-center gap-2">
                          <code className="font-mono text-xs text-slate-700">
                            {session.sessionId.slice(0, 8)}...
                          </code>
                          {session.current && (
                            <span className="rounded-full bg-emerald-100 px-2 py-0.5 text-xs font-medium text-emerald-800">
                              Current
                            </span>
                          )}
                        </div>
                        {session.userAgentSummary && (
                          <div className="mt-0.5 max-w-xs truncate text-xs text-slate-500">
                            {session.userAgentSummary}
                          </div>
                        )}
                      </td>
                      <td className="px-4 py-3 font-mono text-xs tabular-nums text-slate-700">
                        {formatUtcDateTime(session.issuedAtUtc)}
                      </td>
                      <td className="px-4 py-3 font-mono text-xs tabular-nums text-slate-700">
                        {formatUtcDateTime(session.expiresAtUtc)}
                      </td>
                      <td className="px-4 py-3 font-mono text-xs text-slate-600">
                        {session.clientIpMasked ?? '—'}
                      </td>
                      <td className="py-3 pl-4 text-right">
                        <Button
                          variant="secondary"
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

      <section className="rounded-xl border border-slate-200 bg-slate-50 p-5 text-sm text-slate-600">
        <span className="font-semibold text-slate-800">Phase 1 Security Milestone Active:</span>{' '}
        FX Spot deal capture, Maker-Checker approval, and blotter workflows are scheduled for the
        next delivery phase and are intentionally not enabled yet.
      </section>
    </div>
  );
}
