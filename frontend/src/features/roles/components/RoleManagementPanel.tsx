import { useState } from 'react';
import { Button } from '../../../components/ui/Button';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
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
    <div className="space-y-6">
      <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <div className="flex items-center gap-2">
              <p className="text-xs font-semibold uppercase tracking-wider text-blue-700">
                Dynamic RBAC Governance (ADR-0007)
              </p>
              {!canUpdatePermissions && !canCreate && (
                <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-semibold text-slate-700">
                  Read-Only
                </span>
              )}
            </div>
            <h2 className="mt-1 text-xl font-bold text-slate-900">Roles & Permissions</h2>
            <p className="text-sm text-slate-600">
              Configure custom roles and role-to-permission matrices with Permission-Level SoD
              (SOD-01..07) and atomic session revocation.
            </p>
          </div>
          {canCreate && (
            <Button onClick={() => setShowCreateModal(true)}>+ Create Custom Role</Button>
          )}
        </div>

        {error && (
          <div className="mt-4">
            <ErrorBanner problem={error} />
          </div>
        )}

        {successMessage && (
          <div
            role="status"
            className="mt-4 rounded-lg border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900"
          >
            {successMessage}
          </div>
        )}

        {loading ? (
          <div role="status" className="py-12 text-center text-sm text-slate-500">
            Loading roles and permission catalog...
          </div>
        ) : (
          <div className="mt-6 grid gap-6 lg:grid-cols-12">
            <aside className="space-y-2 lg:col-span-4" aria-label="RBAC Roles list">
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
                    className={`w-full rounded-lg border p-3.5 text-left transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600 ${
                      isSelected
                        ? 'border-blue-600 bg-blue-50/70'
                        : 'border-slate-200 bg-white hover:bg-slate-50'
                    }`}
                  >
                    <div className="flex items-center justify-between gap-2">
                      <span className="font-mono text-sm font-bold text-slate-900">
                        {role.code}
                      </span>
                      <StatusBadge tone={roleStatusBadgeTone(role.status)}>
                        {role.status}
                      </StatusBadge>
                    </div>
                    <div className="mt-0.5 text-xs font-medium text-slate-700">{role.name}</div>
                    <div className="mt-2 flex flex-wrap items-center gap-1.5 text-[11px] text-slate-500">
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

            <div className="lg:col-span-8">
              {detailLoading || !selectedRole ? (
                <div role="status" className="py-12 text-center text-sm text-slate-500">
                  Select a role to inspect its permissions...
                </div>
              ) : (
                <div className="space-y-4">
                  <div className="flex flex-wrap items-start justify-between gap-3 rounded-lg border border-slate-200 bg-slate-50 p-4">
                    <div>
                      <div className="flex flex-wrap items-center gap-2">
                        <h3 className="font-mono text-base font-bold text-slate-900">
                          {selectedRole.code}
                        </h3>
                        <StatusBadge tone={permissionPolicyTone(selectedRole.permissionPolicy)}>
                          {permissionPolicyLabel(selectedRole.permissionPolicy)}
                        </StatusBadge>
                        {selectedRole.isSystem && (
                          <span className="rounded bg-slate-200 px-2 py-0.5 text-[11px] font-semibold text-slate-700">
                            System
                          </span>
                        )}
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

                  <div className="flex gap-2 border-b border-slate-200 pb-2">
                    <button
                      type="button"
                      onClick={() => setActiveTab('permissions')}
                      className={`rounded-lg px-3 py-1.5 text-sm font-semibold ${
                        activeTab === 'permissions'
                          ? 'bg-blue-700 text-white'
                          : 'text-slate-600 hover:bg-slate-100'
                      }`}
                    >
                      Permission Matrix ({selectedRole.authorities.length})
                    </button>
                    <button
                      type="button"
                      onClick={() => setActiveTab('audit')}
                      className={`rounded-lg px-3 py-1.5 text-sm font-semibold ${
                        activeTab === 'audit'
                          ? 'bg-blue-700 text-white'
                          : 'text-slate-600 hover:bg-slate-100'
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
      </section>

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
