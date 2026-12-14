import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Button } from '../../../components/ui/Button';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
import { Input } from '../../../components/ui/Input';
import { formatUtcDateTime } from '../../../lib/formatUtcDate';
import {
  ApiProblemError,
  mapFieldErrors,
  type ProblemDetailPayload,
} from '../../../lib/problemDetailMapper';
import { revokeSessionApi } from '../../auth/api/authApi';
import {
  getUserApi,
  listTargetUserSessionsApi,
  listUserAuditEventsApi,
  lockUserApi,
  resetUserPasswordApi,
  unlockUserApi,
  updateUserApi,
  updateUserRolesApi,
} from '../api/usersApi';
import type {
  AdminUserDetail,
  AuditEventPage,
  DeskDetail,
  OneTimeCredentialNotice,
  RoleSummary,
  UserSession,
} from '../types';

export type UserDetailTab = 'overview' | 'roles' | 'security' | 'sessions' | 'audit';

export interface UserDetailModalProps {
  userId: string;
  initialTab?: UserDetailTab;
  roles: RoleSummary[];
  desks: DeskDetail[];
  canAdmin: boolean;
  canRevokeSessions: boolean;
  currentUserId: string;
  onMutated: () => void;
  onCredentialIssued: (notice: OneTimeCredentialNotice) => void;
  onClose: () => void;
}

function statusBadgeClass(status: AdminUserDetail['status']): string {
  switch (status) {
    case 'ACTIVE':
      return 'bg-emerald-100 text-emerald-800';
    case 'LOCKED':
      return 'bg-red-100 text-red-800';
    case 'DISABLED':
      return 'bg-slate-200 text-slate-700';
  }
}

export function UserDetailModal({
  userId,
  initialTab = 'overview',
  roles,
  desks,
  canAdmin,
  canRevokeSessions,
  currentUserId,
  onMutated,
  onCredentialIssued,
  onClose,
}: UserDetailModalProps) {
  const [activeTab, setActiveTab] = useState<UserDetailTab>(
    initialTab === 'security' && !canAdmin ? 'overview' : initialTab,
  );
  const [detail, setDetail] = useState<AdminUserDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<ProblemDetailPayload | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);

  // Profile edit form state
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [selectedDesks, setSelectedDesks] = useState<string[]>([]);
  const [profileFieldErrors, setProfileFieldErrors] = useState<Record<string, string>>({});

  // Role change form state
  const [selectedRoles, setSelectedRoles] = useState<string[]>([]);
  const [roleDesks, setRoleDesks] = useState<string[]>([]);
  const [roleReason, setRoleReason] = useState('');

  // Security action reasons
  const [lockReason, setLockReason] = useState('');
  const [unlockReason, setUnlockReason] = useState('');
  const [resetReason, setResetReason] = useState('');

  // Sessions & audit tabs
  const [sessions, setSessions] = useState<UserSession[]>([]);
  const [loadingSessions, setLoadingSessions] = useState(false);
  const [auditPage, setAuditPage] = useState<AuditEventPage | null>(null);
  const [auditPageNum, setAuditPageNum] = useState(0);
  const [loadingAudit, setLoadingAudit] = useState(false);

  const activeDesks = desks.filter((d) => d.status === 'ACTIVE');

  const syncFormsFromDetail = useCallback((user: AdminUserDetail) => {
    setFullName(user.fullName);
    setEmail(user.email);
    const deskIds = user.desks.map((d) => d.deskId);
    setSelectedDesks(deskIds);
    setRoleDesks(deskIds);
    setSelectedRoles(user.roles);
  }, []);

  const loadDetail = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await getUserApi(userId);
      setDetail(data);
      syncFormsFromDetail(data);
    } catch (err) {
      if (err instanceof ApiProblemError) {
        setError(err.problem);
      } else {
        setError({
          type: 'https://errors.enterprise.internal/network-error',
          title: 'Failed to Load User',
          status: 0,
          detail: 'Could not retrieve user details.',
          instance: `/api/v1/users/${userId}`,
          errorCode: 'NETWORK_ERROR',
          traceId: 'client-network',
          errors: [],
        });
      }
    } finally {
      setLoading(false);
    }
  }, [syncFormsFromDetail, userId]);

  const loadSessions = useCallback(async () => {
    setLoadingSessions(true);
    setError(null);
    try {
      setSessions(await listTargetUserSessionsApi(userId));
    } catch (err) {
      if (err instanceof ApiProblemError) {
        setError(err.problem);
      }
    } finally {
      setLoadingSessions(false);
    }
  }, [userId]);

  const loadAudit = useCallback(
    async (page: number) => {
      setLoadingAudit(true);
      setError(null);
      try {
        setAuditPage(await listUserAuditEventsApi(userId, page, 15));
      } catch (err) {
        if (err instanceof ApiProblemError) {
          setError(err.problem);
        }
      } finally {
        setLoadingAudit(false);
      }
    },
    [userId],
  );

  useEffect(() => {
    void loadDetail();
  }, [loadDetail]);

  useEffect(() => {
    if (activeTab === 'sessions') {
      void loadSessions();
    } else if (activeTab === 'audit') {
      void loadAudit(auditPageNum);
    }
  }, [activeTab, auditPageNum, loadAudit, loadSessions]);

  useEffect(() => {
    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape' && !busy) {
        onClose();
      }
    }
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [busy, onClose]);

  const isSelf = detail?.userId === currentUserId;
  const isDisabled = detail?.status === 'DISABLED';
  const isPermanentlyLocked = detail?.lockType === 'PERMANENT_ADMIN';
  const isAnyLocked = detail?.status === 'LOCKED' || detail?.lockType !== 'NONE';

  async function handleSaveProfile(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!detail) return;
    setError(null);
    setSuccessMessage(null);
    setProfileFieldErrors({});
    setBusy(true);
    try {
      const updated = await updateUserApi(detail.userId, {
        fullName: fullName.trim(),
        email: email.trim().toLowerCase(),
        deskIds: selectedDesks,
        expectedVersion: detail.version,
      });
      setDetail(updated);
      syncFormsFromDetail(updated);
      setSuccessMessage('User profile updated successfully.');
      onMutated();
    } catch (err) {
      if (err instanceof ApiProblemError) {
        setError(err.problem);
        setProfileFieldErrors(mapFieldErrors(err.problem.errors));
      }
    } finally {
      setBusy(false);
    }
  }

  async function handleSaveRoles(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!detail) return;
    setError(null);
    setSuccessMessage(null);
    if (selectedRoles.length === 0 || roleReason.trim().length < 3) {
      setError({
        type: 'https://errors.enterprise.internal/validation-failed',
        title: 'Validation Failed',
        status: 400,
        detail: 'Select at least one role and provide an audit reason (minimum 3 characters).',
        instance: `/api/v1/users/${detail.userId}/roles`,
        errorCode: 'VALIDATION_ERROR',
        traceId: 'client-validation',
        errors: [],
      });
      return;
    }

    setBusy(true);
    try {
      const updated = await updateUserRolesApi(detail.userId, {
        roleCodes: selectedRoles,
        deskIds: roleDesks,
        reason: roleReason.trim(),
        expectedVersion: detail.version,
      });
      setDetail(updated);
      syncFormsFromDetail(updated);
      setRoleReason('');
      setSuccessMessage('Roles updated and active sessions revoked.');
      onMutated();
    } catch (err) {
      if (err instanceof ApiProblemError) {
        setError(err.problem);
      }
    } finally {
      setBusy(false);
    }
  }

  async function handleLock(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!detail) return;
    setError(null);
    setSuccessMessage(null);
    if (lockReason.trim().length < 3) {
      setError({
        type: 'https://errors.enterprise.internal/validation-failed',
        title: 'Validation Failed',
        status: 400,
        detail: 'Lock reason must be at least 3 characters.',
        instance: `/api/v1/users/${detail.userId}/lock`,
        errorCode: 'VALIDATION_ERROR',
        traceId: 'client-validation',
        errors: [],
      });
      return;
    }

    setBusy(true);
    try {
      const updated = await lockUserApi(detail.userId, {
        expectedVersion: detail.version,
        reason: lockReason.trim(),
      });
      setDetail(updated);
      syncFormsFromDetail(updated);
      setLockReason('');
      setSuccessMessage('User account locked and all active sessions revoked immediately.');
      onMutated();
    } catch (err) {
      if (err instanceof ApiProblemError) {
        setError(err.problem);
      }
    } finally {
      setBusy(false);
    }
  }

  async function handleUnlock(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!detail) return;
    setError(null);
    setSuccessMessage(null);
    if (unlockReason.trim().length < 3) {
      setError({
        type: 'https://errors.enterprise.internal/validation-failed',
        title: 'Validation Failed',
        status: 400,
        detail: 'Unlock reason must be at least 3 characters.',
        instance: `/api/v1/users/${detail.userId}/unlock`,
        errorCode: 'VALIDATION_ERROR',
        traceId: 'client-validation',
        errors: [],
      });
      return;
    }

    setBusy(true);
    try {
      const updated = await unlockUserApi(detail.userId, {
        expectedVersion: detail.version,
        reason: unlockReason.trim(),
      });
      setDetail(updated);
      syncFormsFromDetail(updated);
      setUnlockReason('');
      setSuccessMessage('User account unlocked and failed login counters reset.');
      onMutated();
    } catch (err) {
      if (err instanceof ApiProblemError) {
        setError(err.problem);
      }
    } finally {
      setBusy(false);
    }
  }

  async function handleResetPassword(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!detail) return;
    setError(null);
    setSuccessMessage(null);
    if (resetReason.trim().length < 3) {
      setError({
        type: 'https://errors.enterprise.internal/validation-failed',
        title: 'Validation Failed',
        status: 400,
        detail: 'Password reset reason must be at least 3 characters.',
        instance: `/api/v1/users/${detail.userId}/reset-password`,
        errorCode: 'VALIDATION_ERROR',
        traceId: 'client-validation',
        errors: [],
      });
      return;
    }

    setBusy(true);
    try {
      const result = await resetUserPasswordApi(detail.userId, {
        expectedVersion: detail.version,
        reason: resetReason.trim(),
      });
      setResetReason('');
      onCredentialIssued({
        username: detail.username,
        temporaryPassword: result.temporaryPassword,
        expiresAtUtc: result.expiresAtUtc,
        context: 'PASSWORD_RESET',
        revokedSessionsCount: result.revokedSessionsCount,
      });
      onMutated();
      await loadDetail();
      setSuccessMessage(
        'Temporary password generated (shown in the banner on the User Management page) and all active sessions revoked.',
      );
    } catch (err) {
      if (err instanceof ApiProblemError) {
        setError(err.problem);
      }
    } finally {
      setBusy(false);
    }
  }

  async function handleRevokeSession(sessionId: string) {
    setError(null);
    setBusy(true);
    try {
      await revokeSessionApi(sessionId);
      await loadSessions();
      await loadDetail();
      onMutated();
    } catch (err) {
      if (err instanceof ApiProblemError) {
        setError(err.problem);
      }
    } finally {
      setBusy(false);
    }
  }

  const tabs: Array<{ id: UserDetailTab; label: string }> = [
    { id: 'overview', label: canAdmin ? 'Profile & Desks' : 'Overview' },
    { id: 'roles', label: 'Roles & Authorities' },
    ...(canAdmin ? [{ id: 'security' as const, label: 'Lock & Password' }] : []),
    { id: 'sessions', label: `Sessions (${detail?.activeSessionCount ?? 0})` },
    { id: 'audit', label: 'Audit History' },
  ];

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="user-detail-modal-title"
    >
      <div className="max-h-[92vh] w-full max-w-4xl overflow-y-auto rounded-xl border border-slate-200 bg-white p-6 shadow-xl">
        <div className="flex flex-wrap items-start justify-between gap-4 border-b border-slate-100 pb-4">
          <div>
            <div className="flex flex-wrap items-center gap-2">
              <h2 id="user-detail-modal-title" className="text-lg font-bold text-slate-900">
                {detail ? `${detail.fullName} (${detail.username})` : 'User Details'}
              </h2>
              {detail && (
                <span
                  className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${statusBadgeClass(detail.status)}`}
                >
                  {detail.status}
                </span>
              )}
              {detail?.lockType === 'PERMANENT_ADMIN' && (
                <span className="rounded-full bg-red-50 px-2.5 py-0.5 text-xs font-semibold text-red-700 ring-1 ring-inset ring-red-200">
                  Admin Locked
                </span>
              )}
              {detail?.lockType === 'TEMPORARY_BRUTE_FORCE' && (
                <span className="rounded-full bg-amber-100 px-2.5 py-0.5 text-xs font-semibold text-amber-800">
                  Brute-Force Lockout
                </span>
              )}
              {detail?.mustChangePassword && (
                <span className="rounded-full bg-amber-100 px-2.5 py-0.5 text-xs font-semibold text-amber-900">
                  Must Change Password
                </span>
              )}
              {!canAdmin && (
                <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-semibold text-slate-700">
                  Read-Only Audit Mode
                </span>
              )}
            </div>
            {detail && (
              <p className="mt-1 font-mono text-xs text-slate-500">
                ID: {detail.userId} · Version: v{detail.version} · Failed Attempts:{' '}
                {detail.failedLoginAttempts}
              </p>
            )}
          </div>
          <Button variant="secondary" onClick={onClose} disabled={busy}>
            Close
          </Button>
        </div>

        <nav className="mt-4 flex flex-wrap gap-1 border-b border-slate-200 pb-3" aria-label="User detail sections">
          {tabs.map((tab) => (
            <button
              key={tab.id}
              type="button"
              onClick={() => {
                setActiveTab(tab.id);
                setError(null);
                setSuccessMessage(null);
              }}
              className={`rounded-lg px-3 py-1.5 text-sm font-semibold transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600 ${
                activeTab === tab.id
                  ? 'bg-blue-700 text-white'
                  : 'text-slate-700 hover:bg-slate-100'
              }`}
            >
              {tab.label}
            </button>
          ))}
        </nav>

        {error && (
          <div className="mt-4">
            <ErrorBanner problem={error} />
          </div>
        )}

        {successMessage && (
          <div
            role="status"
            className="mt-4 rounded-lg border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900"
          >
            {successMessage}
          </div>
        )}

        {loading || !detail ? (
          <div role="status" className="py-12 text-center text-sm text-slate-500">
            Loading user details...
          </div>
        ) : (
          <div className="mt-5">
            {activeTab === 'overview' && (
              <div className="space-y-6">
                {detail.lockedReason && (
                  <div className="rounded-lg border border-red-200 bg-red-50 p-4 text-sm text-red-900">
                    <div className="font-semibold">Administrative Lock Metadata</div>
                    <p className="mt-1">Reason: {detail.lockedReason}</p>
                    <p className="mt-1 font-mono text-xs text-red-800">
                      Locked At:{' '}
                      {detail.lockedAtUtc ? formatUtcDateTime(detail.lockedAtUtc) : '—'} · Locked
                      By: {detail.lockedBy ?? '—'}
                    </p>
                  </div>
                )}

                <dl className="grid gap-3 rounded-lg border border-slate-200 bg-slate-50 p-4 text-xs sm:grid-cols-3">
                  <div>
                    <dt className="font-semibold uppercase text-slate-500">Last Login (UTC)</dt>
                    <dd className="mt-1 font-mono tabular-nums text-slate-800">
                      {detail.lastLoginAtUtc ? formatUtcDateTime(detail.lastLoginAtUtc) : 'Never'}
                    </dd>
                  </div>
                  <div>
                    <dt className="font-semibold uppercase text-slate-500">Created (UTC)</dt>
                    <dd className="mt-1 font-mono tabular-nums text-slate-800">
                      {formatUtcDateTime(detail.createdAtUtc)}
                    </dd>
                  </div>
                  <div>
                    <dt className="font-semibold uppercase text-slate-500">Password Updated (UTC)</dt>
                    <dd className="mt-1 font-mono tabular-nums text-slate-800">
                      {detail.passwordChangedAtUtc
                        ? formatUtcDateTime(detail.passwordChangedAtUtc)
                        : 'Initial / Seeded'}
                    </dd>
                  </div>
                </dl>

                <form className="space-y-4" onSubmit={handleSaveProfile} noValidate>
                  <div className="grid gap-4 sm:grid-cols-2">
                    <Input
                      id="edit-fullname"
                      label="Full Name"
                      value={fullName}
                      onChange={(e) => setFullName(e.target.value)}
                      error={profileFieldErrors.fullName}
                      disabled={!canAdmin || isDisabled || busy}
                    />
                    <Input
                      id="edit-email"
                      label="Work Email"
                      type="email"
                      value={email}
                      onChange={(e) => setEmail(e.target.value)}
                      error={profileFieldErrors.email}
                      disabled={!canAdmin || isDisabled || busy}
                    />
                  </div>

                  <fieldset className="space-y-2">
                    <legend className="text-sm font-medium text-slate-700">
                      Assigned Desks (Anti-IDOR)
                    </legend>
                    <div className="grid gap-2 sm:grid-cols-2">
                      {activeDesks.map((desk) => {
                        const checked = selectedDesks.includes(desk.deskId);
                        return (
                          <label
                            key={desk.deskId}
                            className={`flex items-start gap-2.5 rounded-lg border p-3 text-sm ${
                              checked
                                ? 'border-emerald-600 bg-emerald-50/70'
                                : 'border-slate-200 bg-white'
                            } ${canAdmin && !isDisabled ? 'cursor-pointer' : 'opacity-75'}`}
                          >
                            <input
                              type="checkbox"
                              checked={checked}
                              disabled={!canAdmin || isDisabled || busy}
                              onChange={() =>
                                setSelectedDesks((prev) =>
                                  prev.includes(desk.deskId)
                                    ? prev.filter((id) => id !== desk.deskId)
                                    : [...prev, desk.deskId],
                                )
                              }
                              className="mt-0.5 h-4 w-4 rounded border-slate-300 text-emerald-700 focus:ring-emerald-600"
                            />
                            <span>
                              <span className="block font-semibold text-slate-900">{desk.code}</span>
                              <span className="block text-xs text-slate-600">{desk.name}</span>
                            </span>
                          </label>
                        );
                      })}
                    </div>
                  </fieldset>

                  {canAdmin && (
                    <div className="flex justify-end">
                      <Button type="submit" disabled={busy || isDisabled}>
                        {busy ? 'Saving...' : 'Save Profile Changes'}
                      </Button>
                    </div>
                  )}
                </form>
              </div>
            )}

            {activeTab === 'roles' && (
              <div className="space-y-5">
                <div className="rounded-lg border border-slate-200 bg-slate-50 p-4">
                  <h3 className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                    Derived Effective Authorities (Read-Only from RoleAuthorityRegistry)
                  </h3>
                  <div className="mt-2 flex flex-wrap gap-1.5">
                    {detail.authorities.map((auth) => (
                      <span
                        key={auth}
                        className="rounded bg-white px-2 py-0.5 font-mono text-xs text-slate-700 ring-1 ring-inset ring-slate-200"
                      >
                        {auth}
                      </span>
                    ))}
                  </div>
                </div>

                <form className="space-y-4" onSubmit={handleSaveRoles} noValidate>
                  <fieldset className="space-y-2">
                    <legend className="text-sm font-medium text-slate-700">
                      Assigned RBAC Roles
                    </legend>
                    <div className="grid gap-2 sm:grid-cols-2">
                      {roles.map((role) => {
                        const checked = selectedRoles.includes(role.code);
                        return (
                          <label
                            key={role.roleId}
                            className={`flex items-start gap-2.5 rounded-lg border p-3 text-sm ${
                              checked
                                ? 'border-blue-600 bg-blue-50/70'
                                : 'border-slate-200 bg-white'
                            } ${canAdmin && !isDisabled ? 'cursor-pointer' : 'opacity-75'}`}
                          >
                            <input
                              type="checkbox"
                              checked={checked}
                              disabled={!canAdmin || isDisabled || busy}
                              onChange={() =>
                                setSelectedRoles((prev) =>
                                  prev.includes(role.code)
                                    ? prev.filter((c) => c !== role.code)
                                    : [...prev, role.code],
                                )
                              }
                              className="mt-0.5 h-4 w-4 rounded border-slate-300 text-blue-700 focus:ring-blue-600"
                            />
                            <span>
                              <span className="block font-semibold text-slate-900">{role.code}</span>
                              <span className="block text-xs text-slate-600">{role.name}</span>
                            </span>
                          </label>
                        );
                      })}
                    </div>
                  </fieldset>

                  {canAdmin && (
                    <>
                      <fieldset className="space-y-2">
                        <legend className="text-sm font-medium text-slate-700">
                          Desk Scope (updated atomically with roles)
                        </legend>
                        <div className="flex flex-wrap gap-3">
                          {activeDesks.map((desk) => {
                            const checked = roleDesks.includes(desk.deskId);
                            return (
                              <label
                                key={desk.deskId}
                                className="inline-flex cursor-pointer items-center gap-2 rounded-lg border border-slate-200 px-3 py-2 text-xs font-semibold text-slate-800"
                              >
                                <input
                                  type="checkbox"
                                  checked={checked}
                                  disabled={isDisabled || busy}
                                  onChange={() =>
                                    setRoleDesks((prev) =>
                                      prev.includes(desk.deskId)
                                        ? prev.filter((id) => id !== desk.deskId)
                                        : [...prev, desk.deskId],
                                    )
                                  }
                                  className="h-4 w-4 rounded border-slate-300 text-emerald-700"
                                />
                                {desk.code}
                              </label>
                            );
                          })}
                        </div>
                      </fieldset>

                      <Input
                        id="role-change-reason"
                        label="Audit Reason for Role Change (Required)"
                        placeholder="e.g. Approved transfer to FX Spot Supervisor desk (Ticket #412)"
                        value={roleReason}
                        onChange={(e) => setRoleReason(e.target.value)}
                        hint="Changing roles immediately revokes all active sessions for this user."
                        disabled={isDisabled || busy}
                      />

                      <div className="flex justify-end">
                        <Button type="submit" disabled={busy || isDisabled}>
                          {busy ? 'Updating roles...' : 'Update Roles & Revoke Sessions'}
                        </Button>
                      </div>
                    </>
                  )}
                </form>
              </div>
            )}

            {activeTab === 'security' && canAdmin && (
              <div className="space-y-6">
                {/* Lock / Unlock Card */}
                <section className="rounded-lg border border-slate-200 p-5">
                  <h3 className="text-base font-semibold text-slate-900">
                    {isAnyLocked ? 'Unlock Account' : 'Lock Account'}
                  </h3>
                  {isSelf ? (
                    <p className="mt-2 text-sm text-amber-800">
                      Self-protection policy: administrators cannot lock their own account.
                    </p>
                  ) : isDisabled ? (
                    <p className="mt-2 text-sm text-slate-600">
                      Account is DISABLED and cannot be locked or unlocked.
                    </p>
                  ) : (
                    <div className="mt-3 space-y-5">
                      {!isPermanentlyLocked && (
                        <form className="space-y-3" onSubmit={handleLock} noValidate>
                          <Input
                            id="lock-user-reason"
                            label="Lock Reason (Required)"
                            placeholder="e.g. Suspected credential compromise or leave of absence"
                            value={lockReason}
                            onChange={(e) => setLockReason(e.target.value)}
                            hint="Immediately revokes all active Access JWT & Refresh sessions."
                            disabled={busy}
                          />
                          <Button type="submit" variant="danger" disabled={busy}>
                            {busy ? 'Locking...' : 'Lock Account Immediately'}
                          </Button>
                        </form>
                      )}

                      {isAnyLocked && (
                        <form className="space-y-3 border-t border-slate-100 pt-4" onSubmit={handleUnlock} noValidate>
                          <Input
                            id="unlock-user-reason"
                            label="Unlock Reason (Required)"
                            placeholder="e.g. Security review cleared — restore access"
                            value={unlockReason}
                            onChange={(e) => setUnlockReason(e.target.value)}
                            disabled={busy}
                          />
                          <Button type="submit" variant="primary" disabled={busy}>
                            {busy ? 'Unlocking...' : 'Unlock Account'}
                          </Button>
                        </form>
                      )}
                    </div>
                  )}
                </section>

                {/* Admin Reset Password Card */}
                <section className="rounded-lg border border-slate-200 p-5">
                  <h3 className="text-base font-semibold text-slate-900">
                    Administrative Password Reset
                  </h3>
                  <p className="mt-1 text-sm text-slate-600">
                    Generates a 16-character temporary password valid for 24 hours, enforces password
                    change on next login, and immediately revokes all active sessions.
                  </p>
                  {isSelf ? (
                    <p className="mt-2 text-sm text-amber-800">
                      Administrators cannot admin-reset their own password. Use the Change Password
                      action in the header instead.
                    </p>
                  ) : isDisabled || isPermanentlyLocked ? (
                    <p className="mt-2 text-sm text-amber-800">
                      Unlock this administratively locked account before resetting its password.
                    </p>
                  ) : (
                    <form className="mt-4 space-y-3" onSubmit={handleResetPassword} noValidate>
                      <Input
                        id="reset-password-reason"
                        label="Password Reset Reason (Required)"
                        placeholder="e.g. User forgot password — Helpdesk ticket #889"
                        value={resetReason}
                        onChange={(e) => setResetReason(e.target.value)}
                        disabled={busy}
                      />
                      <Button type="submit" variant="danger" disabled={busy}>
                        {busy ? 'Resetting password...' : 'Reset Password & Revoke Sessions'}
                      </Button>
                    </form>
                  )}
                </section>
              </div>
            )}

            {activeTab === 'sessions' && (
              <div>
                {loadingSessions ? (
                  <div role="status" className="py-8 text-center text-sm text-slate-500">
                    Loading active sessions...
                  </div>
                ) : sessions.length === 0 ? (
                  <div className="rounded-lg border border-dashed border-slate-200 py-8 text-center text-sm text-slate-500">
                    No active sessions for this user.
                  </div>
                ) : (
                  <div className="overflow-x-auto">
                    <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
                      <thead>
                        <tr className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                          <th className="py-2 pr-4">Session</th>
                          <th className="px-3 py-2">Issued (UTC)</th>
                          <th className="px-3 py-2">Expires (UTC)</th>
                          <th className="px-3 py-2">Client IP</th>
                          {canRevokeSessions && <th className="py-2 pl-3 text-right">Action</th>}
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-slate-100">
                        {sessions.map((session) => (
                          <tr key={session.sessionId}>
                            <td className="py-2.5 pr-4">
                              <code className="font-mono text-xs text-slate-700">
                                {session.sessionId.slice(0, 8)}...
                              </code>
                              {session.userAgentSummary && (
                                <div className="max-w-xs truncate text-xs text-slate-500">
                                  {session.userAgentSummary}
                                </div>
                              )}
                            </td>
                            <td className="px-3 py-2.5 font-mono text-xs tabular-nums text-slate-700">
                              {formatUtcDateTime(session.issuedAtUtc)}
                            </td>
                            <td className="px-3 py-2.5 font-mono text-xs tabular-nums text-slate-700">
                              {formatUtcDateTime(session.expiresAtUtc)}
                            </td>
                            <td className="px-3 py-2.5 font-mono text-xs text-slate-600">
                              {session.clientIpMasked ?? '—'}
                            </td>
                            {canRevokeSessions && (
                              <td className="py-2.5 pl-3 text-right">
                                <Button
                                  variant="secondary"
                                  disabled={busy}
                                  onClick={() => void handleRevokeSession(session.sessionId)}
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
                )}
              </div>
            )}

            {activeTab === 'audit' && (
              <div className="space-y-4">
                {loadingAudit ? (
                  <div role="status" className="py-8 text-center text-sm text-slate-500">
                    Loading audit events...
                  </div>
                ) : !auditPage || auditPage.items.length === 0 ? (
                  <div className="rounded-lg border border-dashed border-slate-200 py-8 text-center text-sm text-slate-500">
                    No administrative audit events recorded for this user yet.
                  </div>
                ) : (
                  <>
                    <div className="overflow-x-auto">
                      <table className="min-w-full divide-y divide-slate-200 text-left text-xs">
                        <thead>
                          <tr className="font-semibold uppercase tracking-wider text-slate-500">
                            <th className="py-2 pr-3">Occurred (UTC)</th>
                            <th className="px-3 py-2">Action</th>
                            <th className="px-3 py-2">Outcome</th>
                            <th className="px-3 py-2">Actor</th>
                            <th className="px-3 py-2">Trace ID</th>
                            <th className="py-2 pl-3">Redacted Diff</th>
                          </tr>
                        </thead>
                        <tbody className="divide-y divide-slate-100">
                          {auditPage.items.map((ev) => (
                            <tr key={ev.eventId}>
                              <td className="whitespace-nowrap py-2.5 pr-3 font-mono tabular-nums text-slate-700">
                                {formatUtcDateTime(ev.occurredAtUtc)}
                              </td>
                              <td className="px-3 py-2.5 font-mono font-semibold text-slate-900">
                                {ev.action}
                              </td>
                              <td className="px-3 py-2.5">
                                <span
                                  className={`rounded-full px-2 py-0.5 font-semibold ${
                                    ev.outcome === 'SUCCESS'
                                      ? 'bg-emerald-100 text-emerald-800'
                                      : 'bg-red-100 text-red-800'
                                  }`}
                                >
                                  {ev.outcome}
                                </span>
                              </td>
                              <td className="px-3 py-2.5 font-mono text-slate-600">
                                {ev.actorRole}
                                <div className="text-[11px] text-slate-400">
                                  {ev.actorId.slice(0, 8)}...
                                </div>
                              </td>
                              <td className="px-3 py-2.5 font-mono text-slate-600">
                                {ev.traceId.slice(0, 12)}...
                              </td>
                              <td className="max-w-xs py-2.5 pl-3 font-mono text-[11px] text-slate-700">
                                <div className="truncate" title={JSON.stringify(ev.redactedDiff)}>
                                  {JSON.stringify(ev.redactedDiff)}
                                </div>
                              </td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>

                    <div className="flex items-center justify-between text-xs text-slate-600">
                      <span>
                        Page {auditPage.page + 1} of {Math.max(1, auditPage.totalPages)} (
                        {auditPage.totalElements} events)
                      </span>
                      <div className="flex gap-2">
                        <Button
                          variant="secondary"
                          disabled={auditPageNum <= 0 || loadingAudit}
                          onClick={() => setAuditPageNum((p) => Math.max(0, p - 1))}
                        >
                          Previous
                        </Button>
                        <Button
                          variant="secondary"
                          disabled={auditPageNum + 1 >= auditPage.totalPages || loadingAudit}
                          onClick={() => setAuditPageNum((p) => p + 1)}
                        >
                          Next
                        </Button>
                      </div>
                    </div>
                  </>
                )}
              </div>
            )}
          </div>
        )}
      </div>
    </div>
  );
}
