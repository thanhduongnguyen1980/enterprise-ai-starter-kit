import {
  Spinner,
  Table,
  TableBody,
  TableCell,
  TableHeader,
  TableHeaderCell,
  TableRow,
  Tag,
  makeStyles,
  mergeClasses,
} from '@fluentui/react-components';
import { ArrowClockwise20Regular, SignOut20Regular } from '@fluentui/react-icons';
import { useState } from 'react';
import { Button } from '../../../components/ui/Button';
import { CommandBar } from '../../../components/ui/CommandBar';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
import { useFlatTableStyles } from '../../../components/ui/flatTableStyles';
import { PageHeader } from '../../../components/ui/PageHeader';
import { StatusBadge } from '../../../components/ui/StatusBadge';
import { StatusBanner } from '../../../components/ui/StatusBanner';
import { formatUtcDateTime } from '../../../lib/formatUtcDate';
import { toProblemDetail } from '../../../lib/problemDetailMapper';
import { revokeSessionApi } from '../api/authApi';
import { useSessions } from '../api/useSessions';
import { useAuth } from '../context/AuthProvider';
import type { UserSession } from '../types';

const useStyles = makeStyles({
  responsiveTag: {
    maxWidth: '100%',
    '& .fui-Tag__primaryText': {
      overflow: 'hidden',
      textOverflow: 'ellipsis',
      whiteSpace: 'nowrap',
    },
  },
});

export function SessionPanel() {
  const styles = useStyles();
  const tableStyles = useFlatTableStyles();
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
    <div className="min-w-0 space-y-6">
      <section className="min-w-0">
        <PageHeader
          title={user.fullName}
          subtitle={
            <span className="inline-flex min-w-0 flex-wrap items-center gap-x-2">
              <span className="font-semibold text-brand-fg">Authenticated Principal</span>
              <span aria-hidden="true">·</span>
              <span className="min-w-0 break-all">
                Username: <code className="font-mono text-ink">{user.username}</code>
              </span>
            </span>
          }
          actions={
            <>
              <Button
                variant="secondary"
                size="small"
                icon={<ArrowClockwise20Regular />}
                onClick={handleRefreshProfile}
                disabled={busyAction !== null}
              >
                {busyAction === 'profile' ? 'Refreshing...' : 'Refresh Profile'}
              </Button>
              <Button
                variant="secondary"
                size="small"
                icon={<SignOut20Regular className="text-status-danger-fg" />}
                onClick={handleLogoutAll}
                disabled={busyAction !== null}
              >
                {busyAction === 'logout-all' ? 'Signing out...' : 'Sign Out All Devices'}
              </Button>
            </>
          }
        />

        <div className="grid grid-cols-1 divide-y divide-stroke border-b border-stroke bg-surface md:grid-cols-2 md:divide-x md:divide-y-0">
          <div className="min-w-0 py-4 md:pr-6">
            <h2 className="text-xs font-semibold text-ink-muted">Assigned Roles</h2>
            <div className="mt-2 flex min-w-0 flex-wrap gap-1.5">
              {user.roles.map((role) => (
                <Tag
                  key={role}
                  size="small"
                  appearance="outline"
                  className={styles.responsiveTag}
                >
                  {role}
                </Tag>
              ))}
            </div>
          </div>

          <div className="min-w-0 py-4 md:pl-6">
            <h2 className="text-xs font-semibold text-ink-muted">Desk Scope (Anti-IDOR)</h2>
            <div className="mt-2 flex min-w-0 flex-wrap gap-1.5">
              {user.desks.length > 0 ? (
                user.desks.map((desk) => (
                  <Tag
                    key={desk.deskId}
                    size="small"
                    appearance="outline"
                    className={styles.responsiveTag}
                    title={`${desk.code} — ${desk.name}`}
                  >
                    {desk.code} — {desk.name}
                  </Tag>
                ))
              ) : (
                <span className="text-sm text-ink-muted">
                  Global / Administrative scope (no single desk binding)
                </span>
              )}
            </div>
          </div>
        </div>
      </section>

      <section className="min-w-0">
        <div className="pb-2">
          <h2 className="text-base font-semibold text-ink">Active Sessions</h2>
          <p className="text-sm text-ink-muted">
            Rotating HttpOnly refresh sessions tracked in PostgreSQL.
          </p>
        </div>

        <CommandBar className="px-0">
          <Button
            variant="ghost"
            size="small"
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

        <div className="mt-2 min-w-0">
          {loadingSessions ? (
            <div
              role="status"
              className="flex items-center justify-center gap-2.5 py-8 text-sm text-ink-muted"
            >
              <Spinner size="small" aria-hidden="true" />
              <span>Loading active sessions...</span>
            </div>
          ) : sessions.length === 0 ? (
            <div className="border-b border-stroke py-8 text-center text-sm text-ink-muted">
              No active sessions found.
            </div>
          ) : (
            <div className="w-full max-w-full overflow-x-auto pb-1">
              <Table
                size="small"
                aria-label="Active sessions"
                className={mergeClasses(tableStyles.table, tableStyles.minW520)}
              >
                <TableHeader>
                  <TableRow>
                    <TableHeaderCell className={mergeClasses(tableStyles.headerCell, 'min-w-[210px]')}>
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
                      className={mergeClasses(
                        tableStyles.headerCell,
                        'hidden min-w-[120px] md:table-cell',
                      )}
                    >
                      Client IP
                    </TableHeaderCell>
                    <TableHeaderCell
                      className={mergeClasses(
                        tableStyles.headerCell,
                        tableStyles.headerCellRight,
                        'min-w-[105px]',
                      )}
                    >
                      Action
                    </TableHeaderCell>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {sessions.map((session) => (
                    <TableRow key={session.sessionId}>
                      <TableCell
                        className={mergeClasses(tableStyles.cell, 'min-w-[210px] max-w-[280px]')}
                      >
                        <div className="min-w-0 space-y-0.5">
                          <div className="flex flex-wrap items-center gap-1.5">
                            <code className="break-all font-mono text-xs text-ink">
                              {session.sessionId.slice(0, 8)}...
                            </code>
                            {session.current && <StatusBadge tone="success">Current</StatusBadge>}
                          </div>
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
                          disabled={busyAction !== null}
                          onClick={() => void handleRevokeSession(session)}
                        >
                          {busyAction === `revoke-${session.sessionId}` ? 'Revoking...' : 'Revoke'}
                        </Button>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </div>
          )}
        </div>
      </section>

      <StatusBanner tone="info" role="note">
        <span className="font-semibold text-ink">Phase 1 Security Milestone Active:</span>{' '}
        <span className="text-ink-secondary">
          FX Spot deal capture, Maker-Checker approval, and blotter workflows are scheduled for the
          next delivery phase and are intentionally not enabled yet.
        </span>
      </StatusBanner>
    </div>
  );
}
