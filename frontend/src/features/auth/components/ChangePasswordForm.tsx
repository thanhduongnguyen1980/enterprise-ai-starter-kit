import { useState, type FormEvent } from 'react';
import { Button } from '../../../components/ui/Button';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
import { Input } from '../../../components/ui/Input';
import {
  ApiProblemError,
  mapFieldErrors,
  type ProblemDetailPayload,
} from '../../../lib/problemDetailMapper';
import type { ChangePasswordRequest } from '../types';

export interface ChangePasswordFormProps {
  username: string;
  mandatory?: boolean;
  onSubmit: (payload: ChangePasswordRequest) => Promise<void>;
  onCancel?: () => void;
  onSignOut?: () => Promise<void>;
}

interface FieldErrors {
  currentPassword?: string;
  newPassword?: string;
  confirmPassword?: string;
}

export function ChangePasswordForm({
  username,
  mandatory = false,
  onSubmit,
  onCancel,
  onSignOut,
}: ChangePasswordFormProps) {
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPasswords, setShowPasswords] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});
  const [serverError, setServerError] = useState<ProblemDetailPayload | null>(null);

  function validateClient(): FieldErrors {
    const errors: FieldErrors = {};
    if (!currentPassword) {
      errors.currentPassword = 'Current password is required.';
    }
    if (!newPassword) {
      errors.newPassword = 'New password is required.';
    } else if (newPassword.length < 12) {
      errors.newPassword = 'New password must be at least 12 characters long.';
    } else if (newPassword === currentPassword) {
      errors.newPassword = 'New password must be different from your current password.';
    }
    if (confirmPassword !== newPassword) {
      errors.confirmPassword = 'Password confirmation does not match.';
    }
    return errors;
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setServerError(null);

    const validation = validateClient();
    setFieldErrors(validation);
    if (Object.keys(validation).length > 0) {
      return;
    }

    setSubmitting(true);
    try {
      await onSubmit({ currentPassword, newPassword });
    } catch (error) {
      if (error instanceof ApiProblemError) {
        setServerError(error.problem);
        const mapped = mapFieldErrors(error.problem.errors);
        setFieldErrors({
          currentPassword: mapped.currentPassword,
          newPassword: mapped.newPassword,
        });
      } else {
        setServerError({
          type: 'https://errors.enterprise.internal/network-error',
          title: 'Password Change Failed',
          status: 0,
          detail: 'Unable to reach the authentication service. Please try again.',
          instance: '/api/v1/auth/change-password',
          errorCode: 'NETWORK_ERROR',
          traceId: 'client-network',
          errors: [],
        });
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="mx-auto max-w-lg rounded-xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8">
      <div>
        <span
          className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-semibold ${
            mandatory
              ? 'bg-amber-100 text-amber-900'
              : 'bg-blue-50 text-blue-800'
          }`}
        >
          {mandatory ? 'Action Required' : 'Account Security'}
        </span>
        <h2 className="mt-2 text-xl font-bold text-slate-900">Change Password</h2>
        <p className="mt-1 text-sm text-slate-600">
          {mandatory
            ? `Your account (${username}) uses a temporary password and requires a password update before accessing workspace resources.`
            : `Update password for ${username}. All active sessions will be signed out upon success.`}
        </p>
      </div>

      {serverError && (
        <div className="mt-5">
          <ErrorBanner problem={serverError} />
        </div>
      )}

      <form className="mt-6 space-y-4" onSubmit={handleSubmit} noValidate>
        <Input
          id="change-current-password"
          label="Current Password"
          type={showPasswords ? 'text' : 'password'}
          autoComplete="current-password"
          value={currentPassword}
          onChange={(e) => setCurrentPassword(e.target.value)}
          error={fieldErrors.currentPassword}
          disabled={submitting}
        />

        <Input
          id="change-new-password"
          label="New Password"
          type={showPasswords ? 'text' : 'password'}
          autoComplete="new-password"
          value={newPassword}
          onChange={(e) => setNewPassword(e.target.value)}
          error={fieldErrors.newPassword}
          hint="Minimum 12 characters with uppercase, lowercase, digit, and special character."
          disabled={submitting}
        />

        <Input
          id="change-confirm-password"
          label="Confirm New Password"
          type={showPasswords ? 'text' : 'password'}
          autoComplete="new-password"
          value={confirmPassword}
          onChange={(e) => setConfirmPassword(e.target.value)}
          error={fieldErrors.confirmPassword}
          disabled={submitting}
        />

        <label className="flex items-center gap-2 text-xs font-medium text-slate-600">
          <input
            type="checkbox"
            checked={showPasswords}
            onChange={(e) => setShowPasswords(e.target.checked)}
            className="h-4 w-4 rounded border-slate-300 text-blue-700 focus:ring-blue-600"
          />
          Show passwords
        </label>

        <div className="flex flex-wrap items-center justify-end gap-2 pt-2">
          {onCancel && !mandatory && (
            <Button variant="secondary" onClick={onCancel} disabled={submitting}>
              Cancel
            </Button>
          )}
          {mandatory && onSignOut && (
            <Button variant="secondary" onClick={() => void onSignOut()} disabled={submitting}>
              Sign out
            </Button>
          )}
          <Button type="submit" disabled={submitting}>
            {submitting ? 'Updating password...' : 'Update Password'}
          </Button>
        </div>
      </form>
    </div>
  );
}
