import { KeyReset20Regular, LockClosed20Regular, LockOpen20Regular } from '@fluentui/react-icons';
import { useState, type FormEvent } from 'react';
import { Button } from '../../../components/ui/Button';
import { Input } from '../../../components/ui/Input';
import {
  createClientValidationProblem,
  toProblemDetail,
  type ProblemDetailPayload,
} from '../../../lib/problemDetailMapper';
import { lockUserApi, resetUserPasswordApi, unlockUserApi } from '../api/usersApi';
import type { AdminUserDetail, OneTimeCredentialNotice } from '../types';

export interface UserSecurityTabProps {
  detail: AdminUserDetail;
  currentUserId: string;
  busy: boolean;
  onBusyChange: (busy: boolean) => void;
  onError: (problem: ProblemDetailPayload | null) => void;
  onSuccess: (message: string | null) => void;
  onUpdated: (user: AdminUserDetail) => void;
  onReloadRequested: () => Promise<void>;
  onCredentialIssued: (notice: OneTimeCredentialNotice) => void;
}

export function UserSecurityTab({
  detail,
  currentUserId,
  busy,
  onBusyChange,
  onError,
  onSuccess,
  onUpdated,
  onReloadRequested,
  onCredentialIssued,
}: UserSecurityTabProps) {
  const [lockReason, setLockReason] = useState('');
  const [unlockReason, setUnlockReason] = useState('');
  const [resetReason, setResetReason] = useState('');

  const isSelf = detail.userId === currentUserId;
  const isDisabled = detail.status === 'DISABLED';
  const isPermanentlyLocked = detail.lockType === 'PERMANENT_ADMIN';
  const isAnyLocked = detail.status === 'LOCKED' || detail.lockType !== 'NONE';

  async function handleLock(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    onError(null);
    onSuccess(null);
    if (lockReason.trim().length < 3) {
      onError(
        createClientValidationProblem(
          'Lock reason must be at least 3 characters.',
          `/api/v1/users/${detail.userId}/lock`,
        ),
      );
      return;
    }

    onBusyChange(true);
    try {
      const updated = await lockUserApi(detail.userId, {
        expectedVersion: detail.version,
        reason: lockReason.trim(),
      });
      setLockReason('');
      onUpdated(updated);
      onSuccess('User account locked and all active sessions revoked immediately.');
    } catch (err) {
      onError(
        toProblemDetail(
          err,
          'Lock User Failed',
          'Could not lock the user account. Verify connectivity and try again.',
          `/api/v1/users/${detail.userId}/lock`,
        ),
      );
    } finally {
      onBusyChange(false);
    }
  }

  async function handleUnlock(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    onError(null);
    onSuccess(null);
    if (unlockReason.trim().length < 3) {
      onError(
        createClientValidationProblem(
          'Unlock reason must be at least 3 characters.',
          `/api/v1/users/${detail.userId}/unlock`,
        ),
      );
      return;
    }

    onBusyChange(true);
    try {
      const updated = await unlockUserApi(detail.userId, {
        expectedVersion: detail.version,
        reason: unlockReason.trim(),
      });
      setUnlockReason('');
      onUpdated(updated);
      onSuccess('User account unlocked and failed login counters reset.');
    } catch (err) {
      onError(
        toProblemDetail(
          err,
          'Unlock User Failed',
          'Could not unlock the user account. Verify connectivity and try again.',
          `/api/v1/users/${detail.userId}/unlock`,
        ),
      );
    } finally {
      onBusyChange(false);
    }
  }

  async function handleResetPassword(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    onError(null);
    onSuccess(null);
    if (resetReason.trim().length < 3) {
      onError(
        createClientValidationProblem(
          'Password reset reason must be at least 3 characters.',
          `/api/v1/users/${detail.userId}/reset-password`,
        ),
      );
      return;
    }

    onBusyChange(true);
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
      await onReloadRequested();
      onSuccess(
        'Temporary password generated (shown in the banner on the User Management page) and all active sessions revoked.',
      );
    } catch (err) {
      onError(
        toProblemDetail(
          err,
          'Password Reset Failed',
          'Could not reset the user password. Verify connectivity and try again.',
          `/api/v1/users/${detail.userId}/reset-password`,
        ),
      );
    } finally {
      onBusyChange(false);
    }
  }

  return (
    <div className="space-y-6">
      <section className="border-b border-stroke pb-5">
        <h3 className="mb-3 border-b border-stroke pb-2 text-base font-semibold text-ink">
          {isAnyLocked ? 'Unlock Account' : 'Lock Account'}
        </h3>
        {isSelf ? (
          <p className="mt-2 text-sm text-status-warning-fg">
            Self-protection policy: administrators cannot lock their own account.
          </p>
        ) : isDisabled ? (
          <p className="mt-2 text-sm text-ink-muted">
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
                <Button
                  type="submit"
                  variant="danger"
                  icon={<LockClosed20Regular />}
                  disabled={busy}
                >
                  {busy ? 'Locking...' : 'Lock Account Immediately'}
                </Button>
              </form>
            )}

            {isAnyLocked && (
              <form
                className="space-y-3 border-t border-stroke pt-4"
                onSubmit={handleUnlock}
                noValidate
              >
                <Input
                  id="unlock-user-reason"
                  label="Unlock Reason (Required)"
                  placeholder="e.g. Security review cleared — restore access"
                  value={unlockReason}
                  onChange={(e) => setUnlockReason(e.target.value)}
                  disabled={busy}
                />
                <Button
                  type="submit"
                  variant="primary"
                  icon={<LockOpen20Regular />}
                  disabled={busy}
                >
                  {busy ? 'Unlocking...' : 'Unlock Account'}
                </Button>
              </form>
            )}
          </div>
        )}
      </section>

      <section>
        <h3 className="mb-2 border-b border-stroke pb-2 text-base font-semibold text-ink">
          Administrative Password Reset
        </h3>
        <p className="mt-1 text-sm text-ink-muted">
          Generates a 16-character temporary password valid for 24 hours, enforces password change on
          next login, and immediately revokes all active sessions.
        </p>
        {isSelf ? (
          <p className="mt-2 text-sm text-status-warning-fg">
            Administrators cannot admin-reset their own password. Use the Change Password action in
            the header instead.
          </p>
        ) : isDisabled || isPermanentlyLocked ? (
          <p className="mt-2 text-sm text-status-warning-fg">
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
            <Button
              type="submit"
              variant="danger"
              icon={<KeyReset20Regular />}
              disabled={busy}
            >
              {busy ? 'Resetting password...' : 'Reset Password & Revoke Sessions'}
            </Button>
          </form>
        )}
      </section>
    </div>
  );
}
