import { useCallback, useState } from 'react';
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

  const tabs: Array<{ id: UserDetailTab; label: string }> = [
    { id: 'overview', label: canAdmin ? 'Profile & Desks' : 'Overview' },
    { id: 'roles', label: 'Roles & Authorities' },
    ...(canAdmin ? [{ id: 'security' as const, label: 'Lock & Password' }] : []),
    { id: 'sessions', label: `Sessions (${detail?.activeSessionCount ?? 0})` },
    { id: 'audit', label: 'Audit History' },
  ];

  const badges = (
    <>
      {detail && <StatusBadge tone={userStatusBadgeTone(detail.status)}>{detail.status}</StatusBadge>}
      {detail?.lockType === 'PERMANENT_ADMIN' && (
        <span className="rounded-full bg-red-50 px-2.5 py-0.5 text-xs font-semibold text-red-700 ring-1 ring-inset ring-red-200">
          Admin Locked
        </span>
      )}
      {detail?.lockType === 'TEMPORARY_BRUTE_FORCE' && (
        <StatusBadge tone="warning">Brute-Force Lockout</StatusBadge>
      )}
      {detail?.mustChangePassword && <StatusBadge tone="warning">Must Change Password</StatusBadge>}
      {!canAdmin && (
        <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-semibold text-slate-700">
          Read-Only Audit Mode
        </span>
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
        className="mt-4 flex flex-wrap gap-1 border-b border-slate-200 pb-3"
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
            className={`rounded-lg px-3 py-1.5 text-sm font-semibold transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600 ${
              activeTab === tab.id
                ? 'bg-blue-700 text-white'
                : 'text-slate-700 hover:bg-slate-100'
            }`}
          >
            {tab.label}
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
          className="mt-4 rounded-lg border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900"
        >
          {successMessage}
        </div>
      )}

      {loading || !detail ? (
        <div role="status" className="py-12 text-center text-sm text-slate-500">
          Loading user details...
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
