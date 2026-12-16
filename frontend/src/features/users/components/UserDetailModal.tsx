import { Spinner, makeStyles, mergeClasses, tokens } from '@fluentui/react-components';
import {
  CheckmarkCircle20Regular,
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
  canRevokeSessions: boolean;
  currentUserId: string;
  onMutated: () => void;
  onCredentialIssued: (notice: OneTimeCredentialNotice) => void;
  onClose: () => void;
}

const useStyles = makeStyles({
  tabButton: {
    borderBottomWidth: '2px',
    borderBottomStyle: 'solid',
    borderBottomColor: 'transparent',
    color: tokens.colorNeutralForeground2,
    ':hover': {
      color: tokens.colorNeutralForeground1,
      backgroundColor: tokens.colorSubtleBackgroundHover,
    },
  },
  tabButtonActive: {
    borderBottomColor: tokens.colorBrandStroke1,
    color: tokens.colorNeutralForeground1,
    fontWeight: tokens.fontWeightSemibold,
  },
});

export function UserDetailModal({
  userId,
  initialTab = 'overview',
  roles,
  desks,
  canAdmin,
  canRevokeSessions,
  currentUserId,
  onMutated,
  onCredentialIssued,
  onClose,
}: UserDetailModalProps) {
  const styles = useStyles();
  const [activeTab, setActiveTab] = useState<UserDetailTab>(
    initialTab === 'security' && !canAdmin ? 'overview' : initialTab,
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
    { id: 'overview', label: canAdmin ? 'Profile & Desks' : 'Overview', icon: <Person20Regular /> },
    { id: 'roles', label: 'Roles & Authorities', icon: <ShieldKeyhole20Regular /> },
    ...(canAdmin
      ? [{ id: 'security' as const, label: 'Lock & Password', icon: <LockClosed20Regular /> }]
      : []),
    {
      id: 'sessions',
      label: `Sessions (${detail?.activeSessionCount ?? 0})`,
      icon: <Desktop20Regular />,
    },
    { id: 'audit', label: 'Audit History', icon: <History20Regular /> },
  ];

  const badges = (
    <>
      {detail && <StatusBadge tone={userStatusBadgeTone(detail.status)}>{detail.status}</StatusBadge>}
      {detail?.lockType === 'PERMANENT_ADMIN' && <StatusBadge tone="danger">Admin Locked</StatusBadge>}
      {detail?.lockType === 'TEMPORARY_BRUTE_FORCE' && (
        <StatusBadge tone="warning">Brute-Force Lockout</StatusBadge>
      )}
      {detail?.mustChangePassword && <StatusBadge tone="warning">Must Change Password</StatusBadge>}
      {!canAdmin && <StatusBadge tone="neutral">Read-Only Audit Mode</StatusBadge>}
    </>
  );

  return (
    <Modal
      titleId="user-detail-modal-title"
      title={detail ? `${detail.fullName} (${detail.username})` : 'User Details'}
      badges={badges}
      subtitle={
        detail ? (
          <p className="mt-1 font-mono text-xs text-slate-500">
            ID: {detail.userId} · Version: v{detail.version} · Failed Attempts:{' '}
            {detail.failedLoginAttempts}
          </p>
        ) : undefined
      }
      maxWidthClass="max-w-4xl"
      closeDisabled={busy}
      onClose={onClose}
    >
      <nav
        className="mt-4 flex flex-wrap gap-2 border-b border-slate-200"
        aria-label="User detail sections"
      >
        {tabs.map((tab) => (
          <button
            key={tab.id}
            type="button"
            onClick={() => {
              setActiveTab(tab.id);
              setError(null);
              setSuccessMessage(null);
            }}
            aria-current={activeTab === tab.id ? 'page' : undefined}
            className={mergeClasses(
              '-mb-px inline-flex items-center gap-1.5 px-3 py-2 text-sm transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-700',
              styles.tabButton,
              activeTab === tab.id && styles.tabButtonActive,
            )}
          >
            <span aria-hidden="true" className="shrink-0">
              {tab.icon}
            </span>
            <span>{tab.label}</span>
          </button>
        ))}
      </nav>

      {error && (
        <div className="mt-4">
          <ErrorBanner problem={error} />
        </div>
      )}

      {successMessage && (
        <div
          role="status"
          className="mt-4 flex items-center gap-2 rounded border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900"
        >
          <CheckmarkCircle20Regular aria-hidden="true" className="shrink-0 text-emerald-700" />
          <span>{successMessage}</span>
        </div>
      )}

      {loading || !detail ? (
        <div
          role="status"
          className="flex items-center justify-center gap-2.5 py-12 text-sm text-slate-600"
        >
          <Spinner size="small" aria-hidden="true" />
          <span>Loading user details...</span>
        </div>
      ) : (
        <div className="mt-5">
          {activeTab === 'overview' && (
            <UserProfileTab
              detail={detail}
              desks={desks}
              canAdmin={canAdmin}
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
              canAdmin={canAdmin}
              busy={busy}
              onBusyChange={setBusy}
              onError={setError}
              onSuccess={setSuccessMessage}
              onUpdated={handleUpdated}
            />
          )}

          {activeTab === 'security' && canAdmin && (
            <UserSecurityTab
              detail={detail}
              currentUserId={currentUserId}
              busy={busy}
              onBusyChange={setBusy}
              onError={setError}
              onSuccess={setSuccessMessage}
              onUpdated={handleUpdated}
              onReloadRequested={handleReloadAfterAction}
              onCredentialIssued={onCredentialIssued}
            />
          )}

          {activeTab === 'sessions' && (
            <UserSessionsTab
              userId={userId}
              canRevokeSessions={canRevokeSessions}
              busy={busy}
              onBusyChange={setBusy}
              onError={setError}
              onSessionRevoked={handleReloadAfterAction}
            />
          )}

          {activeTab === 'audit' && (
            <AuditEventsTable resourceType="USER" resourceId={userId} pageSize={15} />
          )}
        </div>
      )}
    </Modal>
  );
}
