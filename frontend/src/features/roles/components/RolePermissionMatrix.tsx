import { Checkbox, makeStyles, mergeClasses, tokens } from '@fluentui/react-components';
import { ArrowReset20Regular, Save20Regular, ShieldKeyhole16Regular } from '@fluentui/react-icons';
import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { Button } from '../../../components/ui/Button';
import { Input } from '../../../components/ui/Input';
import { StatusBanner } from '../../../components/ui/StatusBanner';
import {
  createClientValidationProblem,
  toProblemDetail,
  type ProblemDetailPayload,
} from '../../../lib/problemDetailMapper';
import { updateRolePermissionsApi } from '../api/rolesApi';
import {
  SYSTEM_ADMIN_REQUIRED_FLOOR,
  WRITE_ACTIONS,
  type PermissionItem,
  type RoleDetail,
  type UpdateRolePermissionsResponse,
} from '../types';

export interface RolePermissionMatrixProps {
  role: RoleDetail;
  permissions: PermissionItem[];
  canUpdatePermissions: boolean;
  onError: (problem: ProblemDetailPayload | null) => void;
  onSaved: (response: UpdateRolePermissionsResponse) => void;
}

const useStyles = makeStyles({
  permRow: {
    borderLeftWidth: '2px',
    borderLeftStyle: 'solid',
    borderLeftColor: 'transparent',
    backgroundColor: tokens.colorNeutralBackground1,
    ':hover': {
      backgroundColor: tokens.colorSubtleBackgroundHover,
    },
  },
  permRowChecked: {
    borderLeftColor: tokens.colorBrandStroke1,
    backgroundColor: tokens.colorNeutralBackground2,
  },
});

export function RolePermissionMatrix({
  role,
  permissions,
  canUpdatePermissions,
  onError,
  onSaved,
}: RolePermissionMatrixProps) {
  const styles = useStyles();
  const [selectedCodes, setSelectedCodes] = useState<string[]>(role.authorities);
  const [reason, setReason] = useState('');
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    setSelectedCodes(role.authorities);
    setReason('');
  }, [role.roleId, role.version, role.authorities]);

  const groupedByResource = useMemo(() => {
    const groups = new Map<string, PermissionItem[]>();
    for (const perm of permissions) {
      const list = groups.get(perm.resource) ?? [];
      list.push(perm);
      groups.set(perm.resource, list);
    }
    return Array.from(groups.entries());
  }, [permissions]);

  const selectedSet = useMemo(() => new Set(selectedCodes), [selectedCodes]);

  const hasChanges = useMemo(() => {
    if (selectedCodes.length !== role.authorities.length) {
      return true;
    }
    const baseline = new Set(role.authorities);
    return selectedCodes.some((code) => !baseline.has(code));
  }, [selectedCodes, role.authorities]);

  function isPermissionLocked(perm: PermissionItem): boolean {
    if (!canUpdatePermissions || saving) {
      return true;
    }
    if (role.permissionPolicy === 'LOCKED_CORE_ADMIN') {
      if (SYSTEM_ADMIN_REQUIRED_FLOOR.has(perm.code) || perm.resource === 'FX_DEAL') {
        return true;
      }
    }
    if (role.permissionPolicy === 'LOCKED_READ_ONLY' && WRITE_ACTIONS.has(perm.action)) {
      return true;
    }
    return false;
  }

  function togglePermission(code: string) {
    setSelectedCodes((prev) =>
      prev.includes(code) ? prev.filter((item) => item !== code) : [...prev, code],
    );
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    onError(null);

    if (reason.trim().length < 3) {
      onError(
        createClientValidationProblem(
          'Provide an audit reason (minimum 3 characters) before saving role permissions.',
          `/api/v1/roles/${role.roleId}/permissions`,
        ),
      );
      return;
    }

    setSaving(true);
    try {
      const response = await updateRolePermissionsApi(role.roleId, {
        permissionCodes: [...selectedCodes].sort(),
        reason: reason.trim(),
        expectedVersion: role.version,
      });
      setReason('');
      onSaved(response);
    } catch (err) {
      onError(
        toProblemDetail(
          err,
          'Permission Update Failed',
          'Could not save role permissions. Verify SoD rules and connectivity.',
          `/api/v1/roles/${role.roleId}/permissions`,
        ),
      );
    } finally {
      setSaving(false);
    }
  }

  return (
    <form onSubmit={handleSubmit} className="space-y-5" noValidate>
      {canUpdatePermissions && role.activeSessionCount > 0 && (
        <StatusBanner tone="warning" role="note" className="text-xs">
          <span className="font-semibold">Immediate Session Revocation Impact:</span> Saving
          permission changes on <code className="font-mono font-semibold">{role.code}</code> will
          immediately revoke{' '}
          <span className="font-semibold tabular-nums">{role.activeSessionCount}</span> active
          session(s) across{' '}
          <span className="font-semibold tabular-nums">{role.assignedUserCount}</span> assigned
          user(s) so stale JWTs cannot retain outdated privileges.
        </StatusBanner>
      )}

      <div className="space-y-5">
        {groupedByResource.map(([resource, items]) => (
          <fieldset key={resource}>
            <legend className="mb-2 text-xs font-semibold text-ink-secondary">
              {resource}{' '}
              <span className="font-normal tabular-nums text-ink-muted">
                ({items.filter((i) => selectedSet.has(i.code)).length}/{items.length})
              </span>
            </legend>
            <div className="divide-y divide-stroke border-y border-stroke">
              {items.map((perm) => {
                const checked = selectedSet.has(perm.code);
                const locked = isPermissionLocked(perm);
                return (
                  <div
                    key={perm.permissionId}
                    className={mergeClasses(
                      'flex items-start px-2.5 py-2 text-xs transition-colors',
                      styles.permRow,
                      checked && styles.permRowChecked,
                      locked && 'opacity-75',
                    )}
                  >
                    <Checkbox
                      checked={checked}
                      disabled={locked}
                      onChange={() => togglePermission(perm.code)}
                      label={
                        <div className="min-w-0 flex-1 break-words">
                          <div className="flex flex-wrap items-center gap-x-2 gap-y-0.5">
                            <span className="font-mono font-semibold text-ink">{perm.code}</span>
                            <span className="font-mono text-[11px] text-ink-muted">
                              {perm.scope}
                            </span>
                            {perm.sensitive && (
                              <span className="inline-flex items-center gap-1 text-[11px] font-medium text-status-warning-fg">
                                <ShieldKeyhole16Regular aria-hidden="true" />
                                Sensitive
                              </span>
                            )}
                          </div>
                          <p className="mt-0.5 text-[11px] leading-snug text-ink-muted">
                            {perm.description}
                          </p>
                        </div>
                      }
                    />
                  </div>
                );
              })}
            </div>
          </fieldset>
        ))}
      </div>

      {canUpdatePermissions && (
        <div className="space-y-3 border-t border-stroke pt-4">
          <Input
            id="role-perm-reason"
            label="Audit Reason for Permission Change (Required)"
            placeholder="e.g. Approved least-privilege Helpdesk password reset scope (Ticket #512)"
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            hint="Server-side Permission-Level SoD (SOD-01..07) is enforced across this role and every assigned user."
            disabled={saving}
          />
          <div className="flex flex-wrap items-center justify-between gap-3">
            <span className="text-xs text-ink-muted tabular-nums">
              Selected: {selectedCodes.length} permission(s) · Version v{role.version}
            </span>
            <div className="flex items-center gap-2">
              <Button
                type="button"
                variant="secondary"
                size="small"
                icon={<ArrowReset20Regular />}
                disabled={!hasChanges || saving}
                onClick={() => setSelectedCodes(role.authorities)}
              >
                Reset
              </Button>
              <Button
                type="submit"
                size="small"
                icon={<Save20Regular />}
                disabled={!hasChanges || saving}
              >
                {saving ? 'Saving permissions...' : 'Save Permissions & Revoke Sessions'}
              </Button>
            </div>
          </div>
        </div>
      )}
    </form>
  );
}
