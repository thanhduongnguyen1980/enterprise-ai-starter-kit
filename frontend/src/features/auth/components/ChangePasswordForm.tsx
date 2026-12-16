import { Checkbox } from '@fluentui/react-components';
import { Key20Regular, SignOut20Regular } from '@fluentui/react-icons';
import { useState, type FormEvent } from 'react';
import { Button } from '../../../components/ui/Button';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
import { Input } from '../../../components/ui/Input';
import { StatusBadge } from '../../../components/ui/StatusBadge';
import {
  ApiProblemError,
  createNetworkProblem,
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
        setServerError(
          createNetworkProblem(
            'Password Change Failed',
            'Unable to reach the authentication service. Please try again.',
            '/api/v1/auth/change-password',
          ),
        );
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="max-w-xl bg-white">
      <div className="border-b border-slate-200 pb-4">
        <StatusBadge tone={mandatory ? 'warning' : 'info'}>
          {mandatory ? 'Action Required' : 'Account Security'}
        </StatusBadge>
        <h2 className="mt-2 text-xl font-semibold text-slate-900">Change Password</h2>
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

        <Checkbox
          checked={showPasswords}
          onChange={(_ev, data) => setShowPasswords(Boolean(data.checked))}
          label="Show passwords"
        />

        <div className="flex flex-wrap items-center justify-end gap-2 border-t border-slate-200 pt-4">
          {onCancel && !mandatory && (
            <Button variant="secondary" onClick={onCancel} disabled={submitting}>
              Cancel
            </Button>
          )}
          {mandatory && onSignOut && (
            <Button
              variant="secondary"
              icon={<SignOut20Regular />}
              onClick={() => void onSignOut()}
              disabled={submitting}
            >
              Sign out
            </Button>
          )}
          <Button type="submit" icon={<Key20Regular />} disabled={submitting}>
            {submitting ? 'Updating password...' : 'Update Password'}
          </Button>
        </div>
      </form>
    </div>
  );
}
