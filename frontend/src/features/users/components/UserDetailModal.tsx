import { Spinner, Tab, TabList, Tag, makeStyles } from '@fluentui/react-components';
import {
  Desktop20Regular,
  History20Regular,
  LockClosed20Regular,
  Person20Regular,
  ShieldKeyhole20Regular,
} from '@fluentui/react-icons';
import { useCallback, useState, type ReactNode } from 'react';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
import { Modal } from '../../../components/ui/Modal';
import { StatusBadge } from '../../../components/ui/StatusBadge';
import { StatusBanner } from '../../../components/ui/StatusBanner';
import { AuditEventsTable } from '../../audit/components/AuditEventsTable';
import { useUserDetail } from '../api/useUserDetail';
import {
  userStatusBadgeTone,
  type AdminUserDetail,
  type DeskDetail,
  type OneTimeCredentialNotice,
  type RoleSummary,
} from '../types';
import { UserProfileTab } from './UserProfileTab';
import { UserRolesTab } from './UserRolesTab';
import { UserSecurityTab } from './UserSecurityTab';
import { UserSessionsTab } from './UserSessionsTab';

export type UserDetailTab = 'overview' | 'roles' | 'security' | 'sessions' | 'audit';

export interface UserDetailModalProps {
  userId: string;
  initialTab?: UserDetailTab;
  roles: RoleSummary[];
  desks: DeskDetail[];
  canAdmin: boolean;
  canUpdateUser: boolean;
  canAssignRoles: boolean;
  canLockUser: boolean;
  canResetPassword: boolean;
  canViewAudit: boolean;
  canViewSessions?: boolean;
  canRevokeSessions: boolean;
  currentUserId: string;
  onMutated: () => void;
  onCredentialIssued: (notice: OneTimeCredentialNotice) => void;
  onClose: () => void;
}

const useStyles = makeStyles({
  tabList: {
    flexWrap: 'wrap',
  },
});

export function UserDetailModal({
  userId,
  initialTab = 'overview',
  roles,
  desks,
  canAdmin,
  canUpdateUser,
  canAssignRoles,
  canLockUser,
  canResetPassword,
  canViewAudit,
  canViewSessions = false,
  canRevokeSessions,
  currentUserId,
  onMutated,
  onCredentialIssued,
  onClose,
}: UserDetailModalProps) {
  const styles = useStyles();
  const canManageSecurity = canLockUser || canResetPassword;
  const canManageProfile = canUpdateUser || canAssignRoles;
  const canMutateAny = canAdmin || canManageProfile || canManageSecurity || canRevokeSessions;
  const [activeTab, setActiveTab] = useState<UserDetailTab>(
    initialTab === 'security' && !canManageSecurity
      ? 'overview'
      : initialTab === 'sessions' && !canViewSessions
        ? 'overview'
        : initialTab === 'audit' && !canViewAudit
          ? 'overview'
          : initialTab,
  );
  const [busy, setBusy] = useState(false);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);
  const { detail, setDetail, loading, error, setError, reload } = useUserDetail(userId);

  const handleUpdated = useCallback(
    (updated: AdminUserDetail) => {
      setDetail(updated);
      onMutated();
    },
    [onMutated, setDetail],
  );

  const handleReloadAfterAction = useCallback(async () => {
    onMutated();
    await reload();
  }, [onMutated, reload]);

  const tabs: Array<{ id: UserDetailTab; label: string; icon: ReactNode }> = [
    { id: 'overview', label: canManageProfile ? 'Profile & Desks' : 'Overview', icon: <Person20Regular /> },
    { id: 'roles', label: 'Roles & Authorities', icon: <ShieldKeyhole20Regular /> },
    ...(canManageSecurity
      ? [{ id: 'security' as const, label: 'Lock & Password', icon: <LockClosed20Regular /> }]
      : []),
    ...(canViewSessions
      ? [
          {
            id: 'sessions' as const,
            label: `Sessions (${detail?.activeSessionCount ?? 0})`,
            icon: <Desktop20Regular />,
          },
        ]
      : []),
    ...(canViewAudit
      ? [{ id: 'audit' as const, label: 'Audit History', icon: <History20Regular /> }]
      : []),
  ];

  const badges = (
    <>
      {detail && <StatusBadge tone={userStatusBadgeTone(detail.status)}>{detail.status}</StatusBadge>}
      {detail?.lockType === 'PERMANENT_ADMIN' && <StatusBadge tone="danger">Admin Locked</StatusBadge>}
      {detail?.lockType === 'TEMPORARY_BRUTE_FORCE' && (
        <StatusBadge tone="warning">Brute-Force Lockout</StatusBadge>
      )}
      {detail?.mustChangePassword && <StatusBadge tone="warning">Must Change Password</StatusBadge>}
      {!canMutateAny && (
        <Tag size="small" appearance="outline">
          Read-Only Audit Mode
        </Tag>
      )}
    </>
  );

  return (
    <Modal
      titleId="user-detail-modal-title"
      title={detail ? `${detail.fullName} (${detail.username})` : 'User Details'}
      badges={badges}
      subtitle={
        detail ? (
          <p className="mt-1 break-all font-mono text-xs text-ink-muted sm:break-normal">
            ID: {detail.userId} · Version: v{detail.version} · Failed Attempts:{' '}
            {detail.failedLoginAttempts}
          </p>
        ) : undefined
      }
      maxWidthClass="max-w-4xl"
      closeDisabled={busy}
      onClose={onClose}
    >
      <div className="mt-2 border-b border-stroke">
        <TabList
          size="small"
          className={styles.tabList}
          aria-label="User detail sections"
          selectedValue={activeTab}
          onTabSelect={(_ev, data) => {
            setActiveTab(data.value as UserDetailTab);
            setError(null);
            setSuccessMessage(null);
          }}
        >
          {tabs.map((tab) => (
            <Tab key={tab.id} value={tab.id} icon={<span aria-hidden="true">{tab.icon}</span>}>
              {tab.label}
            </Tab>
          ))}
        </TabList>
      </div>

      {error && (
        <div className="mt-4">
          <ErrorBanner problem={error} />
        </div>
      )}

      {successMessage && (
        <StatusBanner tone="success" className="mt-4 font-medium">
          {successMessage}
        </StatusBanner>
      )}

      {loading || !detail ? (
        <div
          role="status"
          className="flex items-center justify-center gap-2.5 py-12 text-sm text-ink-muted"
        >
          <Spinner size="small" aria-hidden="true" />
          <span>Loading user details...</span>
        </div>
      ) : (
        <div className="mt-5 min-w-0">
          {activeTab === 'overview' && (
            <UserProfileTab
              detail={detail}
              desks={desks}
              canAdmin={canManageProfile}
              busy={busy}
              onBusyChange={setBusy}
              onError={setError}
              onSuccess={setSuccessMessage}
              onUpdated={handleUpdated}
            />
          )}

          {activeTab === 'roles' && (
            <UserRolesTab
              detail={detail}
              roles={roles}
              desks={desks}
              hasAuthority={(authority: string) => authority === 'USER_ROLE_ASSIGN' && canAssignRoles}
              busy={busy}
              onBusyChange={setBusy}
              onError={setError}
              onSuccess={setSuccessMessage}
              onUpdated={handleUpdated}
            />
          )}

          {activeTab === 'security' && canManageSecurity && (
            <UserSecurityTab
              detail={detail}
              currentUserId={currentUserId}
              canLockUser={canLockUser}
              canResetPassword={canResetPassword}
              busy={busy}
              onBusyChange={setBusy}
              onError={setError}
              onSuccess={setSuccessMessage}
              onUpdated={handleUpdated}
              onReloadRequested={handleReloadAfterAction}
              onCredentialIssued={onCredentialIssued}
            />
          )}

          {activeTab === 'sessions' && canViewSessions && (
            <UserSessionsTab
              userId={userId}
              canRevokeSessions={canRevokeSessions}
              busy={busy}
              onBusyChange={setBusy}
              onError={setError}
              onSessionRevoked={handleReloadAfterAction}
            />
          )}

          {activeTab === 'audit' && canViewAudit && (
            <AuditEventsTable resourceType="USER" resourceId={userId} pageSize={15} />
          )}
        </div>
      )}
    </Modal>
  );
}
