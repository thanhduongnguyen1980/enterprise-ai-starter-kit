import { Tag } from '@fluentui/react-components';
import { ShieldCheckmark20Regular } from '@fluentui/react-icons';
import { useEffect, useState, type FormEvent } from 'react';
import { Button } from '../../../components/ui/Button';
import { Input } from '../../../components/ui/Input';
import {
  createClientValidationProblem,
  toProblemDetail,
  type ProblemDetailPayload,
} from '../../../lib/problemDetailMapper';
import { updateUserRolesApi } from '../api/usersApi';
import type { AdminUserDetail, DeskDetail, RoleSummary } from '../types';
import { DeskSelector, RoleSelector } from './RoleDeskSelector';

export interface UserRolesTabProps {
  detail: AdminUserDetail;
  roles: RoleSummary[];
  desks: DeskDetail[];
  hasAuthority: (authority: string) => boolean;
  busy: boolean;
  onBusyChange: (busy: boolean) => void;
  onError: (problem: ProblemDetailPayload | null) => void;
  onSuccess: (message: string | null) => void;
  onUpdated: (user: AdminUserDetail) => void;
}

export function UserRolesTab({
  detail,
  roles,
  desks,
  hasAuthority,
  busy,
  onBusyChange,
  onError,
  onSuccess,
  onUpdated,
}: UserRolesTabProps) {
  const canAssignRoles = hasAuthority('USER_ROLE_ASSIGN');
  const [selectedRoles, setSelectedRoles] = useState<string[]>(detail.roles);
  const [roleDesks, setRoleDesks] = useState<string[]>(() => detail.desks.map((d) => d.deskId));
  const [roleReason, setRoleReason] = useState('');

  useEffect(() => {
    setSelectedRoles(detail.roles);
    setRoleDesks(detail.desks.map((d) => d.deskId));
  }, [detail]);

  const isDisabled = detail.status === 'DISABLED';

  function toggleRole(code: string) {
    setSelectedRoles((prev) =>
      prev.includes(code) ? prev.filter((item) => item !== code) : [...prev, code],
    );
  }

  function toggleDesk(deskId: string) {
    setRoleDesks((prev) =>
      prev.includes(deskId) ? prev.filter((id) => id !== deskId) : [...prev, deskId],
    );
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    onError(null);
    onSuccess(null);

    if (selectedRoles.length === 0 || roleReason.trim().length < 3) {
      onError(
        createClientValidationProblem(
          'Select at least one role and provide an audit reason (minimum 3 characters).',
          `/api/v1/users/${detail.userId}/roles`,
        ),
      );
      return;
    }

    onBusyChange(true);
    try {
      const updated = await updateUserRolesApi(detail.userId, {
        roleCodes: selectedRoles,
        deskIds: roleDesks,
        reason: roleReason.trim(),
        expectedVersion: detail.version,
      });
      setRoleReason('');
      onUpdated(updated);
      onSuccess('Roles updated and active sessions revoked.');
    } catch (err) {
      onError(
        toProblemDetail(
          err,
          'Role Update Failed',
          'Could not update role assignments. Verify connectivity and try again.',
          `/api/v1/users/${detail.userId}/roles`,
        ),
      );
    } finally {
      onBusyChange(false);
    }
  }

  return (
    <div className="space-y-5">
      <div className="border-b border-stroke pb-4">
        <h3 className="text-xs font-semibold text-ink-muted">
          Derived Effective Authorities (Read-Only)
        </h3>
        <div className="mt-2 flex flex-wrap gap-1.5">
          {detail.authorities.map((auth) => (
            <Tag key={auth} size="extra-small" appearance="outline" className="font-mono">
              {auth}
            </Tag>
          ))}
        </div>
      </div>

      <form className="space-y-4" onSubmit={handleSubmit} noValidate>
        <RoleSelector
          roles={roles}
          selectedRoles={selectedRoles}
          onToggle={toggleRole}
          legend="Assigned RBAC Roles"
          disabled={busy}
          readOnly={!canAssignRoles || isDisabled}
        />

        {canAssignRoles && (
          <>
            <DeskSelector
              desks={desks}
              selectedDesks={roleDesks}
              onToggle={toggleDesk}
              legend="Desk Scope (updated atomically with roles)"
              disabled={busy}
              readOnly={isDisabled}
              compact
            />

            <Input
              id="role-change-reason"
              label="Audit Reason for Role Change (Required)"
              placeholder="e.g. Approved transfer to FX Spot Supervisor desk (Ticket #412)"
              value={roleReason}
              onChange={(e) => setRoleReason(e.target.value)}
              hint="Changing roles immediately revokes all active sessions for this user."
              disabled={isDisabled || busy}
            />

            <div className="flex justify-end border-t border-stroke pt-4">
              <Button
                type="submit"
                size="small"
                icon={<ShieldCheckmark20Regular />}
                disabled={busy || isDisabled}
              >
                {busy ? 'Updating roles...' : 'Update Roles & Revoke Sessions'}
              </Button>
            </div>
          </>
        )}
      </form>
    </div>
  );
}
