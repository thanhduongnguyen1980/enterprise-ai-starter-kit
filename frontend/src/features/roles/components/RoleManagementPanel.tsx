import {
  Spinner,
  Tab,
  TabList,
  Tag,
  makeStyles,
  mergeClasses,
  tokens,
} from '@fluentui/react-components';
import { Add20Regular, Edit20Regular } from '@fluentui/react-icons';
import { useState } from 'react';
import { Button } from '../../../components/ui/Button';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
import { PageHeader } from '../../../components/ui/PageHeader';
import { StatusBanner } from '../../../components/ui/StatusBanner';
import { AuditEventsTable } from '../../audit/components/AuditEventsTable';
import { useAuth } from '../../auth/context/AuthProvider';
import { useRoles } from '../api/useRoles';
import {
  permissionPolicyLabel,
  type RoleDetail,
  type UpdateRolePermissionsResponse,
} from '../types';
import { CreateRoleModal } from './CreateRoleModal';
import { EditRoleModal } from './EditRoleModal';
import { RolePermissionMatrix } from './RolePermissionMatrix';

const useStyles = makeStyles({
  tabList: {
    flexWrap: 'wrap',
  },
  roleRow: {
    borderLeftWidth: '3px',
    borderLeftStyle: 'solid',
    borderLeftColor: 'transparent',
    backgroundColor: tokens.colorNeutralBackground1,
    ':hover': {
      backgroundColor: tokens.colorSubtleBackgroundHover,
    },
  },
  roleRowSelected: {
    borderLeftColor: tokens.colorBrandStroke1,
    backgroundColor: tokens.colorNeutralBackground1Selected,
    ':hover': {
      backgroundColor: tokens.colorNeutralBackground1Selected,
    },
  },
});

export function RoleManagementPanel() {
  const styles = useStyles();
  const { hasAuthority } = useAuth();
  const canCreate = hasAuthority('ROLE_CREATE');
  const canUpdate = hasAuthority('ROLE_UPDATE');
  const canDelete = hasAuthority('ROLE_DELETE');
  const canUpdatePermissions = hasAuthority('ROLE_PERMISSION_UPDATE');
  const canViewAudit = hasAuthority('AUDIT_READ');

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
              <Tag size="small" appearance="outline">
                Read-Only
              </Tag>
            )}
          </span>
        }
        subtitle="Dynamic RBAC Governance (ADR-0007) — Configure custom roles and permission matrices with Permission-Level SoD (SOD-01..07) and atomic session revocation."
        actions={
          canCreate ? (
            <Button size="small" icon={<Add20Regular />} onClick={() => setShowCreateModal(true)}>
              + Create Custom Role
            </Button>
          ) : undefined
        }
      />

      {error && <ErrorBanner problem={error} />}

      {successMessage && (
        <StatusBanner tone="success" className="font-medium">
          {successMessage}
        </StatusBanner>
      )}

      {loading ? (
        <div
          role="status"
          className="flex items-center justify-center gap-2.5 py-12 text-sm text-ink-muted"
        >
          <Spinner size="small" aria-hidden="true" />
          <span>Loading roles and permission catalog...</span>
        </div>
      ) : roles.length === 0 ? (
        <div className="border-y border-stroke py-10 text-center text-sm text-ink-muted">
          No roles found.
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-12 lg:gap-0 lg:divide-x lg:divide-stroke">
          <aside
            className="min-w-0 divide-y divide-stroke border-y border-stroke lg:col-span-4 lg:border-y-0 lg:pr-4"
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
                  className={mergeClasses(
                    'w-full px-3 py-2.5 text-left transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-ink',
                    styles.roleRow,
                    isSelected && styles.roleRowSelected,
                  )}
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="min-w-0 break-all font-mono text-sm font-semibold text-ink sm:break-normal">
                      {role.code}
                    </span>
                    <span className="inline-flex shrink-0 items-center gap-1.5 text-[11px] font-medium text-ink-muted">
                      <span
                        aria-hidden="true"
                        className={`h-2 w-2 rounded-full ${
                          role.status === 'ACTIVE' ? 'bg-status-success-fg' : 'bg-ink-subtle'
                        }`}
                      />
                      {role.status}
                    </span>
                  </div>
                  <div className="mt-0.5 text-xs font-medium text-ink-secondary">{role.name}</div>
                  <div className="mt-1 text-[11px] tabular-nums text-ink-muted">
                    {permissionPolicyLabel(role.permissionPolicy)} · {role.authorities.length}{' '}
                    perms · {role.assignedUserCount} users
                  </div>
                </button>
              );
            })}
          </aside>

          <div className="min-w-0 lg:col-span-8 lg:pl-6">
            {detailLoading || !selectedRole ? (
              <div
                role="status"
                className="flex items-center justify-center gap-2.5 py-12 text-sm text-ink-muted"
              >
                <Spinner size="small" aria-hidden="true" />
                <span>Select a role to inspect its permissions...</span>
              </div>
            ) : (
              <div className="space-y-4">
                <div className="flex flex-wrap items-start justify-between gap-3 border-b border-stroke pb-4">
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <h2 className="font-mono text-base font-semibold text-ink">
                        {selectedRole.code}
                      </h2>
                      <Tag size="small" appearance="outline">
                        {permissionPolicyLabel(selectedRole.permissionPolicy)}
                      </Tag>
                      {selectedRole.isSystem && (
                        <Tag size="extra-small" appearance="outline">
                          System
                        </Tag>
                      )}
                    </div>
                    <p className="mt-1 text-sm font-medium text-ink-secondary">{selectedRole.name}</p>
                    {selectedRole.description && (
                      <p className="mt-0.5 text-xs text-ink-muted">{selectedRole.description}</p>
                    )}
                  </div>
                  {(canUpdate || (canDelete && !selectedRole.isSystem)) && (
                    <Button
                      variant="secondary"
                      size="small"
                      icon={<Edit20Regular />}
                      onClick={() => setShowEditModal(true)}
                    >
                      Edit / Lifecycle
                    </Button>
                  )}
                </div>

                <div className="border-b border-stroke">
                  <TabList
                    size="small"
                    className={styles.tabList}
                    selectedValue={activeTab}
                    onTabSelect={(_ev, data) =>
                      setActiveTab(data.value === 'audit' ? 'audit' : 'permissions')
                    }
                  >
                    <Tab value="permissions">
                      Permission Matrix ({selectedRole.authorities.length})
                    </Tab>
                    {canViewAudit && <Tab value="audit">Audit History</Tab>}
                  </TabList>
                </div>

                {activeTab === 'permissions' || !canViewAudit ? (
                  <RolePermissionMatrix
                    role={selectedRole}
                    permissions={permissions}
                    canUpdatePermissions={canUpdatePermissions}
                    onError={setError}
                    onSaved={handlePermissionsSaved}
                  />
                ) : (
                  <AuditEventsTable
                    resourceType="ROLE"
                    resourceId={selectedRole.roleId}
                    emptyMessage="No administrative audit events recorded for this role yet."
                  />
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
