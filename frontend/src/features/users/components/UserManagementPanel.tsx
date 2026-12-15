import { useState, type FormEvent } from 'react';
import { Button } from '../../../components/ui/Button';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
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
    <div className="space-y-6">
      <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <div className="flex items-center gap-2">
              <p className="text-xs font-semibold uppercase tracking-wider text-blue-700">
                Identity & Access Administration
              </p>
              {!canAdmin && (
                <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-semibold text-slate-700">
                  Read-Only (Auditor)
                </span>
              )}
            </div>
            <h2 className="mt-1 text-xl font-bold text-slate-900">User Management</h2>
            <p className="text-sm text-slate-600">
              Manage institutional accounts, RBAC role assignments (SoD enforced), desk scopes,
              lockout controls, and audit trails.
            </p>
          </div>
          {canCreateUser && <Button onClick={() => setShowCreateModal(true)}>+ Create User</Button>}
        </div>

        <form
          onSubmit={handleSearchSubmit}
          className="mt-6 grid gap-3 border-t border-slate-100 pt-5 sm:grid-cols-2 lg:grid-cols-6"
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
              className="mt-1 block w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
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
              className="mt-1 block w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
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
              className="mt-1 block w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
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
              className="mt-1 block w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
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
      </section>

      {credentialNotice && (
        <OneTimePasswordBanner
          notice={credentialNotice}
          onDismiss={() => setCredentialNotice(null)}
        />
      )}

      {catalogError && <ErrorBanner problem={catalogError} />}
      {error && <ErrorBanner problem={error} />}

      <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
        {loading ? (
          <div role="status" className="py-10 text-center text-sm text-slate-500">
            Loading user directory...
          </div>
        ) : !userPage || userPage.items.length === 0 ? (
          <div className="rounded-lg border border-dashed border-slate-200 py-10 text-center text-sm text-slate-500">
            No users matched the current filter criteria.
          </div>
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
                <thead>
                  <tr className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                    <th className="py-2.5 pr-4">User</th>
                    <th className="px-3 py-2.5">Roles</th>
                    <th className="px-3 py-2.5">Desks</th>
                    <th className="px-3 py-2.5">Status</th>
                    <th className="px-3 py-2.5">Last Login (UTC)</th>
                    <th className="py-2.5 pl-3 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {userPage.items.map((row) => (
                    <tr key={row.userId} className="hover:bg-slate-50/70">
                      <td className="py-3 pr-4">
                        <div className="font-semibold text-slate-900">{row.fullName}</div>
                        <div className="font-mono text-xs text-slate-600">{row.username}</div>
                        <div className="text-xs text-slate-500">{row.email}</div>
                      </td>
                      <td className="px-3 py-3">
                        <div className="flex flex-wrap gap-1">
                          {row.roles.map((r) => (
                            <span
                              key={r}
                              className="rounded bg-blue-50 px-2 py-0.5 text-xs font-semibold text-blue-800 ring-1 ring-inset ring-blue-200"
                            >
                              {r}
                            </span>
                          ))}
                        </div>
                      </td>
                      <td className="px-3 py-3">
                        {row.desks.length > 0 ? (
                          <div className="flex flex-wrap gap-1">
                            {row.desks.map((d) => (
                              <span
                                key={d.deskId}
                                className="rounded bg-emerald-50 px-2 py-0.5 text-xs font-semibold text-emerald-800 ring-1 ring-inset ring-emerald-200"
                              >
                                {d.code}
                              </span>
                            ))}
                          </div>
                        ) : (
                          <span className="text-xs text-slate-400">Global</span>
                        )}
                      </td>
                      <td className="px-3 py-3">
                        <div className="flex flex-col items-start gap-1">
                          <StatusBadge tone={userStatusBadgeTone(row.status)}>
                            {row.status}
                          </StatusBadge>
                          {row.lockType === 'PERMANENT_ADMIN' && (
                            <span className="text-[11px] font-medium text-red-700">Admin Locked</span>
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
                      <td className="whitespace-nowrap px-3 py-3 font-mono text-xs tabular-nums text-slate-600">
                        {row.lastLoginAtUtc ? formatUtcDateTime(row.lastLoginAtUtc) : 'Never'}
                      </td>
                      <td className="whitespace-nowrap py-3 pl-3 text-right">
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

            <div className="mt-4 flex flex-wrap items-center justify-between gap-2 border-t border-slate-100 pt-4 text-xs text-slate-600">
              <span>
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
