import {
  Badge as FluentBadge,
  Checkbox,
  makeStyles,
  mergeClasses,
  tokens,
} from '@fluentui/react-components';
import { ArrowReset20Regular, Save20Regular, Warning20Regular } from '@fluentui/react-icons';
import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { Button } from '../../../components/ui/Button';
import { Input } from '../../../components/ui/Input';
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
  permCard: {
    borderTopColor: tokens.colorNeutralStroke2,
    borderRightColor: tokens.colorNeutralStroke2,
    borderBottomColor: tokens.colorNeutralStroke2,
    borderLeftColor: tokens.colorNeutralStroke2,
    backgroundColor: tokens.colorNeutralBackground1,
    borderRadius: tokens.borderRadiusMedium,
  },
  permCardChecked: {
    borderTopColor: tokens.colorBrandStroke1,
    borderRightColor: tokens.colorBrandStroke1,
    borderBottomColor: tokens.colorBrandStroke1,
    borderLeftColor: tokens.colorBrandStroke1,
    backgroundColor: tokens.colorBrandBackground2,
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
        <div
          role="note"
          className="flex items-start gap-2.5 rounded border border-amber-200 bg-amber-50 px-4 py-3 text-xs text-amber-900"
        >
          <Warning20Regular aria-hidden="true" className="mt-0.5 shrink-0 text-amber-700" />
          <div>
            <span className="font-semibold">Immediate Session Revocation Impact:</span> Saving
            permission changes on <code className="font-mono font-semibold">{role.code}</code>{' '}
            will immediately revoke{' '}
            <span className="font-semibold tabular-nums">{role.activeSessionCount}</span> active
            session(s) across{' '}
            <span className="font-semibold tabular-nums">{role.assignedUserCount}</span> assigned
            user(s) so stale JWTs cannot retain outdated privileges.
          </div>
        </div>
      )}

      <div className="space-y-4">
        {groupedByResource.map(([resource, items]) => (
          <fieldset key={resource} className="border-b border-slate-200 pb-4">
            <legend className="mb-2 text-xs font-semibold uppercase tracking-wider text-slate-600">
              {resource} ({items.filter((i) => selectedSet.has(i.code)).length}/{items.length})
            </legend>
            <div className="grid gap-2 sm:grid-cols-2">
              {items.map((perm) => {
                const checked = selectedSet.has(perm.code);
                const locked = isPermissionLocked(perm);
                return (
                  <div
                    key={perm.permissionId}
                    className={mergeClasses(
                      'flex items-start border px-2 py-1.5 text-xs transition-colors',
                      styles.permCard,
                      checked && styles.permCardChecked,
                      locked && 'opacity-75',
                    )}
                  >
                    <Checkbox
                      checked={checked}
                      disabled={locked}
                      onChange={() => togglePermission(perm.code)}
                      label={
                        <div className="min-w-0 flex-1">
                          <div className="flex flex-wrap items-center gap-1.5">
                            <span className="font-mono font-semibold text-slate-900">
                              {perm.code}
                            </span>
                            <FluentBadge appearance="outline" shape="rounded" size="small">
                              {perm.scope}
                            </FluentBadge>
                            {perm.sensitive && (
                              <FluentBadge
                                appearance="tint"
                                color="warning"
                                shape="rounded"
                                size="small"
                              >
                                Sensitive
                              </FluentBadge>
                            )}
                          </div>
                          <p className="mt-0.5 text-[11px] leading-snug text-slate-600">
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
        <div className="space-y-3 border-t border-slate-200 pt-4">
          <Input
            id="role-perm-reason"
            label="Audit Reason for Permission Change (Required)"
            placeholder="e.g. Approved least-privilege Helpdesk password reset scope (Ticket #512)"
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            hint="Server-side Permission-Level SoD (SOD-01..07) is enforced across this role and every assigned user."
            disabled={saving}
          />
          <div className="flex items-center justify-between gap-3">
            <span className="text-xs text-slate-500 tabular-nums">
              Selected: {selectedCodes.length} permission(s) · Version v{role.version}
            </span>
            <div className="flex items-center gap-2">
              <Button
                type="button"
                variant="secondary"
                icon={<ArrowReset20Regular />}
                disabled={!hasChanges || saving}
                onClick={() => setSelectedCodes(role.authorities)}
              >
                Reset
              </Button>
              <Button
                type="submit"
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
