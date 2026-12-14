import { useEffect, useState, type FormEvent } from 'react';
import { Button } from '../../../components/ui/Button';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
import { Input } from '../../../components/ui/Input';
import {
  ApiProblemError,
  mapFieldErrors,
  type ProblemDetailPayload,
} from '../../../lib/problemDetailMapper';
import { createUserApi } from '../api/usersApi';
import type { CreateUserResponse, DeskDetail, RoleSummary } from '../types';

export interface CreateUserModalProps {
  roles: RoleSummary[];
  desks: DeskDetail[];
  onCreated: (response: CreateUserResponse) => void;
  onClose: () => void;
}

interface FieldErrors {
  username?: string;
  fullName?: string;
  email?: string;
  roleCodes?: string;
  deskIds?: string;
}

const FRONT_OFFICE_ROLES = new Set(['FO_TRADER', 'FO_SUPERVISOR']);

export function CreateUserModal({ roles, desks, onCreated, onClose }: CreateUserModalProps) {
  const [username, setUsername] = useState('');
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [selectedRoles, setSelectedRoles] = useState<string[]>([]);
  const [selectedDesks, setSelectedDesks] = useState<string[]>([]);
  const [submitting, setSubmitting] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});
  const [serverError, setServerError] = useState<ProblemDetailPayload | null>(null);

  const activeDesks = desks.filter((d) => d.status === 'ACTIVE');
  const requiresDesk = selectedRoles.some((role) => FRONT_OFFICE_ROLES.has(role));

  useEffect(() => {
    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape' && !submitting) {
        onClose();
      }
    }
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [onClose, submitting]);

  function toggleRole(code: string) {
    setSelectedRoles((prev) =>
      prev.includes(code) ? prev.filter((item) => item !== code) : [...prev, code],
    );
  }

  function toggleDesk(deskId: string) {
    setSelectedDesks((prev) =>
      prev.includes(deskId) ? prev.filter((item) => item !== deskId) : [...prev, deskId],
    );
  }

  function validateClient(): FieldErrors {
    const errors: FieldErrors = {};
    const trimmedUser = username.trim();
    if (!trimmedUser) {
      errors.username = 'Username is required.';
    } else if (trimmedUser.length < 3 || trimmedUser.length > 64) {
      errors.username = 'Username must be between 3 and 64 characters.';
    }
    if (fullName.trim().length < 2) {
      errors.fullName = 'Full name must be at least 2 characters.';
    }
    if (!email.trim() || !email.includes('@')) {
      errors.email = 'Valid email address is required.';
    }
    if (selectedRoles.length === 0) {
      errors.roleCodes = 'Select at least one RBAC role.';
    }
    if (requiresDesk && selectedDesks.length === 0) {
      errors.deskIds = 'Front Office roles require at least one active desk assignment.';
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
      const response = await createUserApi({
        username: username.trim().toLowerCase(),
        fullName: fullName.trim(),
        email: email.trim().toLowerCase(),
        roleCodes: selectedRoles,
        deskIds: selectedDesks,
      });
      onCreated(response);
    } catch (error) {
      if (error instanceof ApiProblemError) {
        setServerError(error.problem);
        const mapped = mapFieldErrors(error.problem.errors);
        setFieldErrors({
          username: mapped.username,
          fullName: mapped.fullName,
          email: mapped.email,
          roleCodes: mapped.roleCodes,
          deskIds: mapped.deskIds,
        });
      } else {
        setServerError({
          type: 'https://errors.enterprise.internal/network-error',
          title: 'Create User Failed',
          status: 0,
          detail: 'Unable to communicate with the user administration service.',
          instance: '/api/v1/users',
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
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="create-user-modal-title"
    >
      <div className="max-h-[90vh] w-full max-w-2xl overflow-y-auto rounded-xl border border-slate-200 bg-white p-6 shadow-xl">
        <div className="flex items-start justify-between gap-4 border-b border-slate-100 pb-4">
          <div>
            <h2 id="create-user-modal-title" className="text-lg font-bold text-slate-900">
              Create New User
            </h2>
            <p className="mt-1 text-xs text-slate-500">
              A 16-character temporary password (valid 24h) will be generated server-side with
              mandatory password change on first login.
            </p>
          </div>
          <Button variant="secondary" onClick={onClose} disabled={submitting}>
            Close
          </Button>
        </div>

        {serverError && (
          <div className="mt-4">
            <ErrorBanner problem={serverError} />
          </div>
        )}

        <form className="mt-5 space-y-5" onSubmit={handleSubmit} noValidate>
          <div className="grid gap-4 sm:grid-cols-2">
            <Input
              id="create-username"
              label="Username"
              placeholder="e.g. trader_hcm03"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              error={fieldErrors.username}
              hint="Lowercase letters, digits, '.', '_', or '-'"
              disabled={submitting}
            />
            <Input
              id="create-email"
              label="Work Email"
              type="email"
              placeholder="trader.hcm03@tfx.local"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              error={fieldErrors.email}
              disabled={submitting}
            />
          </div>

          <Input
            id="create-fullname"
            label="Full Name"
            placeholder="Nguyen Van A"
            value={fullName}
            onChange={(e) => setFullName(e.target.value)}
            error={fieldErrors.fullName}
            disabled={submitting}
          />

          <fieldset className="space-y-2">
            <legend className="text-sm font-medium text-slate-700">
              RBAC Roles <span className="text-xs font-normal text-slate-500">(SoD enforced)</span>
            </legend>
            <div className="grid gap-2 sm:grid-cols-2">
              {roles.map((role) => {
                const checked = selectedRoles.includes(role.code);
                return (
                  <label
                    key={role.roleId}
                    className={`flex cursor-pointer items-start gap-2.5 rounded-lg border p-3 text-sm transition-colors ${
                      checked
                        ? 'border-blue-600 bg-blue-50/70'
                        : 'border-slate-200 bg-white hover:bg-slate-50'
                    }`}
                  >
                    <input
                      type="checkbox"
                      checked={checked}
                      onChange={() => toggleRole(role.code)}
                      disabled={submitting}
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
            {fieldErrors.roleCodes && (
              <p role="alert" className="text-xs font-medium text-red-700">
                {fieldErrors.roleCodes}
              </p>
            )}
          </fieldset>

          <fieldset className="space-y-2">
            <legend className="text-sm font-medium text-slate-700">
              Desk Scope (Anti-IDOR){' '}
              {requiresDesk ? (
                <span className="font-semibold text-amber-700">— Required for Front Office</span>
              ) : (
                <span className="text-xs font-normal text-slate-500">— Optional for global roles</span>
              )}
            </legend>
            <div className="grid gap-2 sm:grid-cols-2">
              {activeDesks.map((desk) => {
                const checked = selectedDesks.includes(desk.deskId);
                return (
                  <label
                    key={desk.deskId}
                    className={`flex cursor-pointer items-start gap-2.5 rounded-lg border p-3 text-sm transition-colors ${
                      checked
                        ? 'border-emerald-600 bg-emerald-50/70'
                        : 'border-slate-200 bg-white hover:bg-slate-50'
                    }`}
                  >
                    <input
                      type="checkbox"
                      checked={checked}
                      onChange={() => toggleDesk(desk.deskId)}
                      disabled={submitting}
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
            {fieldErrors.deskIds && (
              <p role="alert" className="text-xs font-medium text-red-700">
                {fieldErrors.deskIds}
              </p>
            )}
          </fieldset>

          <div className="flex items-center justify-end gap-2 border-t border-slate-100 pt-4">
            <Button variant="secondary" onClick={onClose} disabled={submitting}>
              Cancel
            </Button>
            <Button type="submit" disabled={submitting}>
              {submitting ? 'Creating user...' : 'Create User'}
            </Button>
          </div>
        </form>
      </div>
    </div>
  );
}
