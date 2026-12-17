import { Select as FluentSelect, makeStyles } from '@fluentui/react-components';
import { Delete20Regular, Save20Regular } from '@fluentui/react-icons';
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
import { deleteRoleApi, updateRoleApi } from '../api/rolesApi';
import type { RoleDetail, RoleStatus } from '../types';

export interface EditRoleModalProps {
  role: RoleDetail;
  canUpdate: boolean;
  canDelete: boolean;
  onUpdated: (role: RoleDetail) => void;
  onDeleted: (roleId: string) => void;
  onClose: () => void;
}

const useStyles = makeStyles({
  fullWidth: {
    marginTop: '4px',
    width: '100%',
  },
});

export function EditRoleModal({
  role,
  canUpdate,
  canDelete,
  onUpdated,
  onDeleted,
  onClose,
}: EditRoleModalProps) {
  const styles = useStyles();
  const [name, setName] = useState(role.name);
  const [description, setDescription] = useState(role.description ?? '');
  const [status, setStatus] = useState<RoleStatus>(role.status);
  const [reason, setReason] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<ProblemDetailPayload | null>(null);

  const canSafelyDelete = canDelete && !role.isSystem && role.assignedUserCount === 0;

  async function handleSave(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(null);

    if (name.trim().length < 2 || reason.trim().length < 3) {
      setError(
        createClientValidationProblem(
          'Display name (min 2 chars) and audit reason (min 3 chars) are required.',
          `/api/v1/roles/${role.roleId}`,
        ),
      );
      return;
    }

    setBusy(true);
    try {
      const updated = await updateRoleApi(role.roleId, {
        name: name.trim(),
        description: description.trim() ? description.trim() : null,
        status,
        reason: reason.trim(),
        expectedVersion: role.version,
      });
      onUpdated(updated);
    } catch (err) {
      setError(
        toProblemDetail(
          err,
          'Update Role Failed',
          'Could not update role metadata.',
          `/api/v1/roles/${role.roleId}`,
        ),
      );
    } finally {
      setBusy(false);
    }
  }

  async function handleDelete() {
    setError(null);
    if (reason.trim().length < 3) {
      setError(
        createClientValidationProblem(
          'Provide an audit reason (minimum 3 characters) before deleting this custom role.',
          `/api/v1/roles/${role.roleId}`,
        ),
      );
      return;
    }

    setBusy(true);
    try {
      await deleteRoleApi(role.roleId, role.version, reason.trim());
      onDeleted(role.roleId);
    } catch (err) {
      setError(
        toProblemDetail(
          err,
          'Delete Role Failed',
          'Could not delete custom role.',
          `/api/v1/roles/${role.roleId}`,
        ),
      );
    } finally {
      setBusy(false);
    }
  }

  return (
    <Modal
      titleId="edit-role-modal-title"
      title={`Edit Role: ${role.code}`}
      subtitle={
        <p className="mt-1 font-mono text-xs text-ink-muted">
          {role.isSystem ? 'System Role (code & active status locked)' : 'Custom Role'} · Version v
          {role.version} · Assigned Users: {role.assignedUserCount}
        </p>
      }
      maxWidthClass="max-w-2xl"
      closeDisabled={busy}
      onClose={onClose}
    >
      <form onSubmit={handleSave} className="mt-4 space-y-4" noValidate>
        {error && <ErrorBanner problem={error} />}

        <Input
          id="edit-role-name"
          label="Display Name"
          value={name}
          onChange={(e) => setName(e.target.value)}
          disabled={busy || !canUpdate}
        />

        <Input
          id="edit-role-description"
          label="Description"
          value={description}
          onChange={(e) => setDescription(e.target.value)}
          disabled={busy || !canUpdate}
        />

        <div>
          <label htmlFor="edit-role-status" className="block text-sm font-medium text-ink">
            Status
          </label>
          <FluentSelect
            id="edit-role-status"
            className={styles.fullWidth}
            value={status}
            disabled={busy || !canUpdate || role.isSystem}
            onChange={(e) => setStatus(e.target.value === 'INACTIVE' ? 'INACTIVE' : 'ACTIVE')}
          >
            <option value="ACTIVE">ACTIVE</option>
            <option value="INACTIVE">INACTIVE (revokes active sessions)</option>
          </FluentSelect>
        </div>

        <Input
          id="edit-role-reason"
          label="Audit Reason (Required)"
          placeholder="e.g. Quarterly RBAC review update (Ticket #515)"
          value={reason}
          onChange={(e) => setReason(e.target.value)}
          disabled={busy}
        />

        <div className="flex flex-wrap items-center justify-between gap-2 border-t border-stroke pt-3">
          <div>
            {canDelete && !role.isSystem && (
              <Button
                type="button"
                variant="danger"
                size="small"
                icon={<Delete20Regular />}
                disabled={busy || !canSafelyDelete}
                onClick={() => void handleDelete()}
              >
                Delete Custom Role
              </Button>
            )}
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <Button type="button" variant="secondary" size="small" disabled={busy} onClick={onClose}>
              Cancel
            </Button>
            {canUpdate && (
              <Button type="submit" size="small" icon={<Save20Regular />} disabled={busy}>
                {busy ? 'Saving...' : 'Save Changes'}
              </Button>
            )}
          </div>
        </div>
      </form>
    </Modal>
  );
}
