import { useState, type FormEvent } from 'react';
import { Button } from '../../../components/ui/Button';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
import { PageHeader } from '../../../components/ui/PageHeader';
import { StatusBadge } from '../../../components/ui/StatusBadge';
import { formatUtcDateTime } from '../../../lib/formatUtcDate';
import { useAuth } from '../../auth/context/AuthProvider';
import { useUserDirectory } from '../api/useUserDirectory';
import {
  parseUserSortOption,
  parseUserStatusFilter,
  userStatusBadgeTone,
  type AdminUserSummary,
  type CreateUserResponse,
  type OneTimeCredentialNotice,
  type SortDirection,
  type UserSortField,
  type UserStatus,
} from '../types';
import { CreateUserModal } from './CreateUserModal';
import { OneTimePasswordBanner } from './OneTimePasswordBanner';
import { UserDetailModal, type UserDetailTab } from './UserDetailModal';

const FILTER_INPUT_CLASSES =
  'mt-1 block h-8 w-full rounded border border-slate-300 bg-white px-2.5 text-sm text-slate-900 placeholder:text-slate-400 focus:border-blue-700 focus:outline-none focus:ring-1 focus:ring-blue-700';

export function UserManagementPanel() {
  const { user, hasAuthority } = useAuth();
  const canCreateUser = hasAuthority('USER_CREATE');
  const canAdmin =
    canCreateUser ||
    hasAuthority('USER_UPDATE') ||
    hasAuthority('USER_ROLE_ASSIGN') ||
    hasAuthority('USER_LOCK') ||
    hasAuthority('USER_PASSWORD_RESET');
  const canRevokeSessions = hasAuthority('SESSION_REVOKE');

  // Filter inputs
  const [queryInput, setQueryInput] = useState('');
  const [appliedQuery, setAppliedQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState<UserStatus | ''>('');
  const [roleFilter, setRoleFilter] = useState('');
  const [sortBy, setSortBy] = useState<UserSortField>('createdAtUtc');
  const [sortDir, setSortDir] = useState<SortDirection>('DESC');
  const [page, setPage] = useState(0);

  const { roles, desks, catalogError, userPage, loading, error, reloadUsers } = useUserDirectory({
    query: appliedQuery,
    status: statusFilter,
    roleCode: roleFilter,
    sortBy,
    sortDir,
    page,
    size: 20,
  });

  const [showCreateModal, setShowCreateModal] = useState(false);
  const [selectedUser, setSelectedUser] = useState<{
    userId: string;
    tab: UserDetailTab;
  } | null>(null);
  const [credentialNotice, setCredentialNotice] = useState<OneTimeCredentialNotice | null>(null);

  function handleSearchSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setPage(0);
    setAppliedQuery(queryInput);
  }

  function handleResetFilters() {
    setQueryInput('');
    setAppliedQuery('');
    setStatusFilter('');
    setRoleFilter('');
    setSortBy('createdAtUtc');
    setSortDir('DESC');
    setPage(0);
  }

  function handleUserCreated(response: CreateUserResponse) {
    setShowCreateModal(false);
    setCredentialNotice({
      username: response.user.username,
      temporaryPassword: response.temporaryPassword,
      expiresAtUtc: response.temporaryPasswordExpiresAtUtc,
      context: 'CREATED',
    });
    void reloadUsers();
  }

  function openUserDetail(row: AdminUserSummary, tab: UserDetailTab) {
    setSelectedUser({ userId: row.userId, tab });
  }

  if (!user) {
    return null;
  }

  return (
    <div className="space-y-5">
      <PageHeader
        title={
          <span className="flex flex-wrap items-center gap-2">
            <span>User Management</span>
            {!canAdmin && <StatusBadge tone="neutral">Read-Only (Auditor)</StatusBadge>}
          </span>
        }
        subtitle="Identity & Access Administration — Manage institutional accounts, RBAC role assignments (SoD enforced), desk scopes, lockout controls, and audit trails."
        actions={
          canCreateUser ? (
            <Button onClick={() => setShowCreateModal(true)}>+ Create User</Button>
          ) : undefined
        }
      />

      <form
        onSubmit={handleSearchSubmit}
        className="grid grid-cols-1 gap-3 border-b border-slate-200 bg-white pb-4 sm:grid-cols-2 lg:grid-cols-6"
      >
        <div className="lg:col-span-2">
          <label htmlFor="user-search-query" className="block text-xs font-medium text-slate-600">
            Search (username, name, email)
          </label>
          <input
            id="user-search-query"
            type="text"
            placeholder="e.g. trader_hcm, @tfx.local..."
            value={queryInput}
            onChange={(e) => setQueryInput(e.target.value)}
            className={FILTER_INPUT_CLASSES}
          />
        </div>

        <div>
          <label htmlFor="user-filter-status" className="block text-xs font-medium text-slate-600">
            Status
          </label>
          <select
            id="user-filter-status"
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(parseUserStatusFilter(e.target.value));
              setPage(0);
            }}
            className={FILTER_INPUT_CLASSES}
          >
            <option value="">All Statuses</option>
            <option value="ACTIVE">ACTIVE</option>
            <option value="LOCKED">LOCKED</option>
            <option value="DISABLED">DISABLED</option>
          </select>
        </div>

        <div>
          <label htmlFor="user-filter-role" className="block text-xs font-medium text-slate-600">
            Role
          </label>
          <select
            id="user-filter-role"
            value={roleFilter}
            onChange={(e) => {
              setRoleFilter(e.target.value);
              setPage(0);
            }}
            className={FILTER_INPUT_CLASSES}
          >
            <option value="">All Roles</option>
            {roles.map((r) => (
              <option key={r.roleId} value={r.code}>
                {r.code}
              </option>
            ))}
          </select>
        </div>

        <div>
          <label htmlFor="user-sort-by" className="block text-xs font-medium text-slate-600">
            Sort By
          </label>
          <select
            id="user-sort-by"
            value={`${sortBy}:${sortDir}`}
            onChange={(e) => {
              const parsed = parseUserSortOption(e.target.value);
              setSortBy(parsed.sortBy);
              setSortDir(parsed.sortDir);
              setPage(0);
            }}
            className={FILTER_INPUT_CLASSES}
          >
            <option value="createdAtUtc:DESC">Newest First</option>
            <option value="username:ASC">Username (A-Z)</option>
            <option value="fullName:ASC">Full Name (A-Z)</option>
            <option value="status:ASC">Status</option>
            <option value="lastLoginAtUtc:DESC">Recent Login</option>
          </select>
        </div>

        <div className="flex items-end gap-2">
          <Button type="submit" fullWidth>
            Search
          </Button>
          <Button variant="secondary" onClick={handleResetFilters}>
            Reset
          </Button>
        </div>
      </form>

      {credentialNotice && (
        <OneTimePasswordBanner
          notice={credentialNotice}
          onDismiss={() => setCredentialNotice(null)}
        />
      )}

      {catalogError && <ErrorBanner problem={catalogError} />}
      {error && <ErrorBanner problem={error} />}

      <section>
        {loading ? (
          <div role="status" className="py-10 text-center text-sm text-slate-600">
            Loading user directory...
          </div>
        ) : !userPage || userPage.items.length === 0 ? (
          <div className="border-b border-slate-200 py-10 text-center text-sm text-slate-600">
            No users matched the current filter criteria.
          </div>
        ) : (
          <>
            <div className="w-full overflow-x-auto">
              <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
                <thead className="border-b border-slate-200 bg-white text-xs font-semibold uppercase tracking-wider text-slate-600">
                  <tr>
                    <th scope="col" className="py-2.5 pr-4">
                      User
                    </th>
                    <th scope="col" className="px-3 py-2.5">
                      Roles
                    </th>
                    <th scope="col" className="hidden px-3 py-2.5 md:table-cell">
                      Desks
                    </th>
                    <th scope="col" className="px-3 py-2.5">
                      Status
                    </th>
                    <th scope="col" className="hidden px-3 py-2.5 text-right md:table-cell">
                      Last Login (UTC)
                    </th>
                    <th scope="col" className="py-2.5 pl-3 text-right">
                      Actions
                    </th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-200 text-slate-800">
                  {userPage.items.map((row) => (
                    <tr key={row.userId} className="h-10 hover:bg-slate-50">
                      <td className="py-2.5 pr-4">
                        <div className="font-semibold text-slate-900">{row.fullName}</div>
                        <div className="font-mono text-xs text-slate-600">{row.username}</div>
                        <div className="text-xs text-slate-600">{row.email}</div>
                      </td>
                      <td className="px-3 py-2.5">
                        <div className="flex flex-wrap gap-1">
                          {row.roles.map((r) => (
                            <StatusBadge key={r} tone="info">
                              {r}
                            </StatusBadge>
                          ))}
                        </div>
                      </td>
                      <td className="hidden px-3 py-2.5 md:table-cell">
                        {row.desks.length > 0 ? (
                          <div className="flex flex-wrap gap-1">
                            {row.desks.map((d) => (
                              <StatusBadge key={d.deskId} tone="success">
                                {d.code}
                              </StatusBadge>
                            ))}
                          </div>
                        ) : (
                          <span className="text-xs text-slate-400">Global</span>
                        )}
                      </td>
                      <td className="px-3 py-2.5">
                        <div className="flex flex-col items-start gap-1">
                          <StatusBadge tone={userStatusBadgeTone(row.status)}>
                            {row.status}
                          </StatusBadge>
                          {row.lockType === 'PERMANENT_ADMIN' && (
                            <span className="text-[11px] font-medium text-red-700">
                              Admin Locked
                            </span>
                          )}
                          {row.lockType === 'TEMPORARY_BRUTE_FORCE' && (
                            <span className="text-[11px] font-medium text-amber-700">
                              Brute-Force Lock
                            </span>
                          )}
                          {row.mustChangePassword && (
                            <span className="rounded bg-amber-100 px-1.5 py-0.5 text-[11px] font-medium text-amber-900">
                              Pwd Reset Req.
                            </span>
                          )}
                        </div>
                      </td>
                      <td className="hidden whitespace-nowrap px-3 py-2.5 text-right font-mono text-xs tabular-nums text-slate-600 md:table-cell">
                        {row.lastLoginAtUtc ? formatUtcDateTime(row.lastLoginAtUtc) : 'Never'}
                      </td>
                      <td className="whitespace-nowrap py-2.5 pl-3 text-right">
                        <div className="inline-flex flex-wrap justify-end gap-1.5">
                          <Button
                            variant="secondary"
                            onClick={() => openUserDetail(row, 'overview')}
                          >
                            {canAdmin ? 'Manage' : 'Inspect'}
                          </Button>
                          {canAdmin && row.userId !== user.userId && row.status !== 'DISABLED' && (
                            <Button
                              variant={row.status === 'LOCKED' ? 'primary' : 'danger'}
                              onClick={() => openUserDetail(row, 'security')}
                            >
                              {row.status === 'LOCKED' ? 'Unlock' : 'Lock / Reset'}
                            </Button>
                          )}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="mt-4 flex flex-wrap items-center justify-between gap-2 border-t border-slate-200 pt-3 text-xs text-slate-600">
              <span className="tabular-nums">
                Page {userPage.page + 1} of {Math.max(1, userPage.totalPages)} (
                {userPage.totalElements} users)
              </span>
              <div className="flex gap-2">
                <Button
                  variant="secondary"
                  disabled={page <= 0 || loading}
                  onClick={() => setPage((p) => Math.max(0, p - 1))}
                >
                  Previous
                </Button>
                <Button
                  variant="secondary"
                  disabled={page + 1 >= userPage.totalPages || loading}
                  onClick={() => setPage((p) => p + 1)}
                >
                  Next
                </Button>
              </div>
            </div>
          </>
        )}
      </section>

      {showCreateModal && canAdmin && (
        <CreateUserModal
          roles={roles}
          desks={desks}
          onCreated={handleUserCreated}
          onClose={() => setShowCreateModal(false)}
        />
      )}

      {selectedUser && (
        <UserDetailModal
          userId={selectedUser.userId}
          initialTab={selectedUser.tab}
          roles={roles}
          desks={desks}
          canAdmin={canAdmin}
          canRevokeSessions={canRevokeSessions}
          currentUserId={user.userId}
          onMutated={() => void reloadUsers()}
          onCredentialIssued={(notice) => setCredentialNotice(notice)}
          onClose={() => setSelectedUser(null)}
        />
      )}
    </div>
  );
}
