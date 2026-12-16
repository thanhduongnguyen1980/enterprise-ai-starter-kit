import { useState } from 'react';
import { Button } from '../../../components/ui/Button';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
import { PageHeader } from '../../../components/ui/PageHeader';
import { StatusBadge } from '../../../components/ui/StatusBadge';
import { AuditEventsTable } from '../../audit/components/AuditEventsTable';
import { useAuth } from '../../auth/context/AuthProvider';
import { useRoles } from '../api/useRoles';
import {
  permissionPolicyLabel,
  permissionPolicyTone,
  roleStatusBadgeTone,
  type RoleDetail,
  type UpdateRolePermissionsResponse,
} from '../types';
import { CreateRoleModal } from './CreateRoleModal';
import { EditRoleModal } from './EditRoleModal';
import { RolePermissionMatrix } from './RolePermissionMatrix';

export function RoleManagementPanel() {
  const { hasAuthority } = useAuth();
  const canCreate = hasAuthority('ROLE_CREATE');
  const canUpdate = hasAuthority('ROLE_UPDATE');
  const canDelete = hasAuthority('ROLE_DELETE');
  const canUpdatePermissions = hasAuthority('ROLE_PERMISSION_UPDATE');

  const {
    roles,
    permissions,
    selectedRoleId,
    selectedRole,
    setSelectedRole,
    loading,
    detailLoading,
    error,
    setError,
    selectRole,
    reload,
  } = useRoles();

  const [activeTab, setActiveTab] = useState<'permissions' | 'audit'>('permissions');
  const [showCreateModal, setShowCreateModal] = useState(false);
  const [showEditModal, setShowEditModal] = useState(false);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);

  function handleRoleCreated(created: RoleDetail) {
    setShowCreateModal(false);
    setSuccessMessage(`Custom role ${created.code} created with 0 permissions.`);
    void reload(created.roleId);
  }

  function handleRoleUpdated(updated: RoleDetail) {
    setShowEditModal(false);
    setSelectedRole(updated);
    setSuccessMessage(`Role ${updated.code} updated (v${updated.version}).`);
    void reload(updated.roleId);
  }

  function handleRoleDeleted() {
    setShowEditModal(false);
    setSuccessMessage('Custom role deleted.');
    void reload(null);
  }

  function handlePermissionsSaved(response: UpdateRolePermissionsResponse) {
    setSelectedRole(response.role);
    setSuccessMessage(
      `Permissions saved for ${response.role.code}. Affected users: ${response.affectedUsersCount}, revoked sessions: ${response.revokedSessionsCount}.`,
    );
    void reload(response.role.roleId);
  }

  return (
    <div className="space-y-5">
      <PageHeader
        title={
          <span className="flex flex-wrap items-center gap-2">
            <span>Roles &amp; Permissions</span>
            {!canUpdatePermissions && !canCreate && (
              <StatusBadge tone="neutral">Read-Only</StatusBadge>
            )}
          </span>
        }
        subtitle="Dynamic RBAC Governance (ADR-0007) — Configure custom roles and permission matrices with Permission-Level SoD (SOD-01..07) and atomic session revocation."
        actions={
          canCreate ? (
            <Button onClick={() => setShowCreateModal(true)}>+ Create Custom Role</Button>
          ) : undefined
        }
      />

      {error && <ErrorBanner problem={error} />}

      {successMessage && (
        <div
          role="status"
          className="rounded border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900"
        >
          {successMessage}
        </div>
      )}

      {loading ? (
        <div role="status" className="py-12 text-center text-sm text-slate-600">
          Loading roles and permission catalog...
        </div>
      ) : roles.length === 0 ? (
        <div className="border-y border-slate-200 py-10 text-center text-sm text-slate-600">
          No roles found.
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-12 lg:gap-0 lg:divide-x lg:divide-slate-200">
          <aside
            className="divide-y divide-slate-200 border-b border-slate-200 lg:col-span-4 lg:border-b-0 lg:pr-4"
            aria-label="RBAC Roles list"
          >
            {roles.map((role) => {
              const isSelected = role.roleId === selectedRoleId;
              return (
                <button
                  key={role.roleId}
                  type="button"
                  onClick={() => {
                    setSuccessMessage(null);
                    selectRole(role.roleId);
                  }}
                  className={`w-full border-l-2 px-3 py-3 text-left transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-blue-700 ${
                    isSelected
                      ? 'border-blue-700 bg-slate-100/80'
                      : 'border-transparent bg-white hover:bg-slate-50'
                  }`}
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-mono text-sm font-semibold text-slate-900">
                      {role.code}
                    </span>
                    <StatusBadge tone={roleStatusBadgeTone(role.status)}>{role.status}</StatusBadge>
                  </div>
                  <div className="mt-0.5 text-xs font-medium text-slate-700">{role.name}</div>
                  <div className="mt-1.5 flex flex-wrap items-center gap-1.5 text-[11px] text-slate-600">
                    <StatusBadge tone={permissionPolicyTone(role.permissionPolicy)}>
                      {permissionPolicyLabel(role.permissionPolicy)}
                    </StatusBadge>
                    <span className="tabular-nums">
                      {role.authorities.length} perms · {role.assignedUserCount} users
                    </span>
                  </div>
                </button>
              );
            })}
          </aside>

          <div className="lg:col-span-8 lg:pl-6">
            {detailLoading || !selectedRole ? (
              <div role="status" className="py-12 text-center text-sm text-slate-600">
                Select a role to inspect its permissions...
              </div>
            ) : (
              <div className="space-y-4">
                <div className="flex flex-wrap items-start justify-between gap-3 border-b border-slate-200 pb-4">
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <h2 className="font-mono text-base font-semibold text-slate-900">
                        {selectedRole.code}
                      </h2>
                      <StatusBadge tone={permissionPolicyTone(selectedRole.permissionPolicy)}>
                        {permissionPolicyLabel(selectedRole.permissionPolicy)}
                      </StatusBadge>
                      {selectedRole.isSystem && <StatusBadge tone="neutral">System</StatusBadge>}
                    </div>
                    <p className="mt-1 text-sm font-medium text-slate-800">{selectedRole.name}</p>
                    {selectedRole.description && (
                      <p className="mt-0.5 text-xs text-slate-600">{selectedRole.description}</p>
                    )}
                  </div>
                  {(canUpdate || (canDelete && !selectedRole.isSystem)) && (
                    <Button variant="secondary" onClick={() => setShowEditModal(true)}>
                      Edit / Lifecycle
                    </Button>
                  )}
                </div>

                <div className="flex gap-6 border-b border-slate-200" role="tablist">
                  <button
                    type="button"
                    role="tab"
                    aria-selected={activeTab === 'permissions'}
                    onClick={() => setActiveTab('permissions')}
                    className={`-mb-px border-b-2 pb-2.5 text-sm transition-colors ${
                      activeTab === 'permissions'
                        ? 'border-blue-700 font-semibold text-slate-900'
                        : 'border-transparent font-normal text-slate-600 hover:text-slate-900'
                    }`}
                  >
                    Permission Matrix ({selectedRole.authorities.length})
                  </button>
                  <button
                    type="button"
                    role="tab"
                    aria-selected={activeTab === 'audit'}
                    onClick={() => setActiveTab('audit')}
                    className={`-mb-px border-b-2 pb-2.5 text-sm transition-colors ${
                      activeTab === 'audit'
                        ? 'border-blue-700 font-semibold text-slate-900'
                        : 'border-transparent font-normal text-slate-600 hover:text-slate-900'
                    }`}
                  >
                    Audit History
                  </button>
                </div>

                {activeTab === 'permissions' ? (
                  <RolePermissionMatrix
                    role={selectedRole}
                    permissions={permissions}
                    canUpdatePermissions={canUpdatePermissions}
                    onError={setError}
                    onSaved={handlePermissionsSaved}
                  />
                ) : (
                  <AuditEventsTable resourceType="ROLE" resourceId={selectedRole.roleId} />
                )}
              </div>
            )}
          </div>
        </div>
      )}

      {showCreateModal && (
        <CreateRoleModal
          onCreated={handleRoleCreated}
          onClose={() => setShowCreateModal(false)}
        />
      )}

      {showEditModal && selectedRole && (
        <EditRoleModal
          role={selectedRole}
          canUpdate={canUpdate}
          canDelete={canDelete}
          onUpdated={handleRoleUpdated}
          onDeleted={handleRoleDeleted}
          onClose={() => setShowEditModal(false)}
        />
      )}
    </div>
  );
}
