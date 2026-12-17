import { Add20Regular } from '@fluentui/react-icons';
import { useState, type FormEvent } from 'react';
import { Button } from '../../../components/ui/Button';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
import { Input } from '../../../components/ui/Input';
import { Modal } from '../../../components/ui/Modal';
import {
  createClientValidationProblem,
  toProblemDetail,
  type ProblemDetailPayload,
} from '../../../lib/problemDetailMapper';
import { createRoleApi } from '../api/rolesApi';
import type { RoleDetail } from '../types';

export interface CreateRoleModalProps {
  onCreated: (role: RoleDetail) => void;
  onClose: () => void;
}

export function CreateRoleModal({ onCreated, onClose }: CreateRoleModalProps) {
  const [code, setCode] = useState('');
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [reason, setReason] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<ProblemDetailPayload | null>(null);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(null);

    const normalizedCode = code.trim().toUpperCase();
    if (!/^[A-Z][A-Z0-9_]{2,31}$/.test(normalizedCode)) {
      setError(
        createClientValidationProblem(
          'Role code must be 3–32 uppercase letters, digits, or underscores starting with a letter.',
          '/api/v1/roles',
        ),
      );
      return;
    }
    if (name.trim().length < 2 || reason.trim().length < 3) {
      setError(
        createClientValidationProblem(
          'Display name (min 2 chars) and audit reason (min 3 chars) are required.',
          '/api/v1/roles',
        ),
      );
      return;
    }

    setSubmitting(true);
    try {
      const created = await createRoleApi({
        code: normalizedCode,
        name: name.trim(),
        description: description.trim() ? description.trim() : null,
        reason: reason.trim(),
      });
      onCreated(created);
    } catch (err) {
      setError(
        toProblemDetail(
          err,
          'Create Role Failed',
          'Could not create custom role. Verify code uniqueness and permissions.',
          '/api/v1/roles',
        ),
      );
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal
      titleId="create-role-modal-title"
      title="Create Custom RBAC Role"
      subtitle={
        <p className="mt-1 text-xs text-ink-muted">
          Deny-by-Default: new custom roles start with <strong>0 permissions</strong>. Grant
          permissions in the matrix after creation.
        </p>
      }
      maxWidthClass="max-w-2xl"
      closeDisabled={submitting}
      onClose={onClose}
    >
      <form onSubmit={handleSubmit} className="mt-4 space-y-4" noValidate>
        {error && <ErrorBanner problem={error} />}

        <div className="grid grid-cols-1 gap-x-6 gap-y-4 md:grid-cols-2">
          <Input
            id="create-role-code"
            label="Role Code (UPPER_SNAKE_CASE)"
            placeholder="e.g. HELPDESK_OPS"
            value={code}
            onChange={(e) => setCode(e.target.value.toUpperCase())}
            hint="Cannot start with reserved prefix SYSTEM_."
            disabled={submitting}
          />

          <Input
            id="create-role-name"
            label="Display Name"
            placeholder="e.g. IT Helpdesk Operator"
            value={name}
            onChange={(e) => setName(e.target.value)}
            disabled={submitting}
          />
        </div>

        <Input
          id="create-role-description"
          label="Description (Optional)"
          placeholder="e.g. Read-only directory lookup and password reset support"
          value={description}
          onChange={(e) => setDescription(e.target.value)}
          disabled={submitting}
        />

        <Input
          id="create-role-reason"
          label="Audit Reason (Required)"
          placeholder="e.g. Approved IAM request Ticket #501"
          value={reason}
          onChange={(e) => setReason(e.target.value)}
          disabled={submitting}
        />

        <div className="flex flex-wrap justify-end gap-2 border-t border-stroke pt-3">
          <Button type="button" variant="secondary" size="small" disabled={submitting} onClick={onClose}>
            Cancel
          </Button>
          <Button type="submit" size="small" icon={<Add20Regular />} disabled={submitting}>
            {submitting ? 'Creating role...' : 'Create Role'}
          </Button>
        </div>
      </form>
    </Modal>
  );
}
