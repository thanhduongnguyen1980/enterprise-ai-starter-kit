import { PersonAdd20Regular } from '@fluentui/react-icons';
import { useState, type FormEvent } from 'react';
import { Button } from '../../../components/ui/Button';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
import { Input } from '../../../components/ui/Input';
import { Modal } from '../../../components/ui/Modal';
import {
  ApiProblemError,
  createNetworkProblem,
  mapFieldErrors,
  type ProblemDetailPayload,
} from '../../../lib/problemDetailMapper';
import { createUserApi } from '../api/usersApi';
import {
  FRONT_OFFICE_ROLES,
  type CreateUserResponse,
  type DeskDetail,
  type RoleSummary,
} from '../types';
import { DeskSelector, RoleSelector } from './RoleDeskSelector';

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

export function CreateUserModal({ roles, desks, onCreated, onClose }: CreateUserModalProps) {
  const [username, setUsername] = useState('');
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [selectedRoles, setSelectedRoles] = useState<string[]>([]);
  const [selectedDesks, setSelectedDesks] = useState<string[]>([]);
  const [submitting, setSubmitting] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});
  const [serverError, setServerError] = useState<ProblemDetailPayload | null>(null);

  const requiresDesk = selectedRoles.some((role) => FRONT_OFFICE_ROLES.has(role));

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
        setServerError(
          createNetworkProblem(
            'Create User Failed',
            'Unable to communicate with the user administration service.',
            '/api/v1/users',
          ),
        );
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal
      titleId="create-user-modal-title"
      title="Create New User"
      subtitle={
        <p className="mt-1 text-xs text-ink-muted">
          A 16-character temporary password (valid 24h) will be generated server-side with mandatory
          password change on first login.
        </p>
      }
      maxWidthClass="max-w-2xl"
      closeDisabled={submitting}
      onClose={onClose}
    >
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

        <RoleSelector
          roles={roles}
          selectedRoles={selectedRoles}
          onToggle={toggleRole}
          disabled={submitting}
          error={fieldErrors.roleCodes}
          legend={
            <>
              RBAC Roles <span className="text-xs font-normal text-ink-muted">(SoD enforced)</span>
            </>
          }
        />

        <DeskSelector
          desks={desks}
          selectedDesks={selectedDesks}
          onToggle={toggleDesk}
          disabled={submitting}
          error={fieldErrors.deskIds}
          legend={
            <>
              Desk Scope (Anti-IDOR){' '}
              {requiresDesk ? (
                <span className="font-semibold text-status-warning-fg">— Required for Front Office</span>
              ) : (
                <span className="text-xs font-normal text-ink-muted">
                  — Optional for global roles
                </span>
              )}
            </>
          }
        />

        <div className="flex flex-wrap items-center justify-end gap-2 border-t border-stroke pt-4">
          <Button variant="secondary" size="small" onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button type="submit" size="small" icon={<PersonAdd20Regular />} disabled={submitting}>
            {submitting ? 'Creating user...' : 'Create User'}
          </Button>
        </div>
      </form>
    </Modal>
  );
}
