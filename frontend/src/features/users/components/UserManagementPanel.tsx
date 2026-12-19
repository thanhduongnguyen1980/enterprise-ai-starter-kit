import {
  Input as FluentInput,
  Select as FluentSelect,
  Spinner,
  Table,
  TableBody,
  TableCell,
  TableHeader,
  TableHeaderCell,
  TableRow,
  Tag,
  makeStyles,
  mergeClasses,
} from '@fluentui/react-components';
import {
  ArrowReset20Regular,
  ChevronLeft20Regular,
  ChevronRight20Regular,
  Eye20Regular,
  LockClosed20Regular,
  LockOpen20Regular,
  PersonAdd20Regular,
  Search20Regular,
  Settings20Regular,
} from '@fluentui/react-icons';
import { useState, type FormEvent } from 'react';
import { Button } from '../../../components/ui/Button';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
import { useFlatTableStyles } from '../../../components/ui/flatTableStyles';
import { PageHeader } from '../../../components/ui/PageHeader';
import { formatUtcDateTime } from '../../../lib/formatUtcDate';
import { useAuth } from '../../auth/context/AuthProvider';
import { useUserDirectory } from '../api/useUserDirectory';
import {
  parseUserSortOption,
  parseUserStatusFilter,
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

const useStyles = makeStyles({
  filterControl: {
    marginTop: '4px',
    width: '100%',
  },
});

const STATUS_DOT_CLASS: Record<UserStatus, string> = {
  ACTIVE: 'bg-status-success-fg',
  LOCKED: 'bg-status-danger-fg',
  DISABLED: 'bg-ink-subtle',
};

export function UserManagementPanel() {
  const styles = useStyles();
  const tableStyles = useFlatTableStyles();
  const { user, hasAuthority } = useAuth();
  const canCreateUser = hasAuthority('USER_CREATE');
  const canUpdateUser = hasAuthority('USER_UPDATE');
  const canAssignRoles = hasAuthority('USER_ROLE_ASSIGN');
  const canLockUser = hasAuthority('USER_LOCK');
  const canResetPassword = hasAuthority('USER_PASSWORD_RESET');
  const canAdmin = canCreateUser || canUpdateUser || canAssignRoles || canLockUser || canResetPassword;
  const canRevokeSessions = hasAuthority('SESSION_REVOKE');
  const canViewSessions = hasAuthority('SESSION_GLOBAL_READ');
  const canViewAudit = hasAuthority('AUDIT_READ');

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
    <div className="min-w-0 space-y-5">
      <PageHeader
        title={
          <span className="flex flex-wrap items-center gap-2">
            <span>User Management</span>
            {!canAdmin && (
              <Tag size="small" appearance="outline">
                Read-Only (Auditor)
              </Tag>
            )}
          </span>
        }
        subtitle="Identity & Access Administration — Manage institutional accounts, RBAC role assignments (SoD enforced), desk scopes, lockout controls, and audit trails."
        actions={
          canCreateUser ? (
            <Button size="small" icon={<PersonAdd20Regular />} onClick={() => setShowCreateModal(true)}>
              + Create User
            </Button>
          ) : undefined
        }
      />

      <form
        onSubmit={handleSearchSubmit}
        className="grid grid-cols-1 gap-2.5 border-b border-stroke bg-surface pb-3 sm:grid-cols-2 lg:flex lg:flex-wrap lg:items-end"
      >
        <div className="min-w-0 sm:col-span-2 lg:min-w-[220px] lg:flex-1">
          <label htmlFor="user-search-query" className="block text-xs font-medium text-ink-muted">
            Search (username, name, email)
          </label>
          <FluentInput
            id="user-search-query"
            size="small"
            type="text"
            placeholder="e.g. trader_hcm, @tfx.local..."
            contentBefore={<Search20Regular aria-hidden="true" />}
            value={queryInput}
            onChange={(e) => setQueryInput(e.target.value)}
            className={styles.filterControl}
          />
        </div>

        <div className="w-full lg:w-36">
          <label htmlFor="user-filter-status" className="block text-xs font-medium text-ink-muted">
            Status
          </label>
          <FluentSelect
            id="user-filter-status"
            size="small"
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(parseUserStatusFilter(e.target.value));
              setPage(0);
            }}
            className={styles.filterControl}
          >
            <option value="">All Statuses</option>
            <option value="ACTIVE">ACTIVE</option>
            <option value="LOCKED">LOCKED</option>
            <option value="DISABLED">DISABLED</option>
          </FluentSelect>
        </div>

        <div className="w-full lg:w-44">
          <label htmlFor="user-filter-role" className="block text-xs font-medium text-ink-muted">
            Role
          </label>
          <FluentSelect
            id="user-filter-role"
            size="small"
            value={roleFilter}
            onChange={(e) => {
              setRoleFilter(e.target.value);
              setPage(0);
            }}
            className={styles.filterControl}
          >
            <option value="">All Roles</option>
            {roles.map((r) => (
              <option key={r.roleId} value={r.code}>
                {r.code}
              </option>
            ))}
          </FluentSelect>
        </div>

        <div className="w-full lg:w-40">
          <label htmlFor="user-sort-by" className="block text-xs font-medium text-ink-muted">
            Sort By
          </label>
          <FluentSelect
            id="user-sort-by"
            size="small"
            value={`${sortBy}:${sortDir}`}
            onChange={(e) => {
              const parsed = parseUserSortOption(e.target.value);
              setSortBy(parsed.sortBy);
              setSortDir(parsed.sortDir);
              setPage(0);
            }}
            className={styles.filterControl}
          >
            <option value="createdAtUtc:DESC">Newest First</option>
            <option value="username:ASC">Username (A-Z)</option>
            <option value="fullName:ASC">Full Name (A-Z)</option>
            <option value="status:ASC">Status</option>
            <option value="lastLoginAtUtc:DESC">Recent Login</option>
          </FluentSelect>
        </div>

        <div className="flex items-center gap-1.5 sm:justify-end lg:justify-start">
          <Button type="submit" size="small" variant="secondary" icon={<Search20Regular />}>
            Search
          </Button>
          <Button variant="ghost" size="small" icon={<ArrowReset20Regular />} onClick={handleResetFilters}>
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

      <section className="min-w-0">
        {loading ? (
          <div
            role="status"
            className="flex items-center justify-center gap-2.5 py-10 text-sm text-ink-muted"
          >
            <Spinner size="small" aria-hidden="true" />
            <span>Loading user directory...</span>
          </div>
        ) : !userPage || userPage.items.length === 0 ? (
          <div className="border-b border-stroke py-10 text-center text-sm text-ink-muted">
            No users matched the current filter criteria.
          </div>
        ) : (
          <>
            <div className="w-full max-w-full overflow-x-auto pb-1">
              <Table
                size="small"
                aria-label="User directory"
                className={mergeClasses(tableStyles.table, tableStyles.minW640)}
              >
                <TableHeader>
                  <TableRow>
                    <TableHeaderCell className={mergeClasses(tableStyles.headerCell, 'min-w-[200px]')}>
                      User
                    </TableHeaderCell>
                    <TableHeaderCell className={mergeClasses(tableStyles.headerCell, 'min-w-[140px]')}>
                      Roles
                    </TableHeaderCell>
                    <TableHeaderCell
                      className={mergeClasses(
                        tableStyles.headerCell,
                        'hidden min-w-[110px] md:table-cell',
                      )}
                    >
                      Desks
                    </TableHeaderCell>
                    <TableHeaderCell className={mergeClasses(tableStyles.headerCell, 'min-w-[110px]')}>
                      Status
                    </TableHeaderCell>
                    <TableHeaderCell
                      className={mergeClasses(
                        tableStyles.headerCell,
                        tableStyles.headerCellRight,
                        'hidden min-w-[165px] md:table-cell',
                      )}
                    >
                      Last Login (UTC)
                    </TableHeaderCell>
                    <TableHeaderCell
                      className={mergeClasses(
                        tableStyles.headerCell,
                        tableStyles.headerCellRight,
                        'min-w-[175px]',
                      )}
                    >
                      Actions
                    </TableHeaderCell>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {userPage.items.map((row) => (
                    <TableRow key={row.userId}>
                      <TableCell className={mergeClasses(tableStyles.cell, 'min-w-[200px] max-w-[260px]')}>
                        <div className="min-w-0 space-y-0.5">
                          <div className="break-words font-semibold text-ink">{row.fullName}</div>
                          <div className="break-all font-mono text-xs text-ink-muted">
                            {row.username}
                          </div>
                          <div className="break-all font-mono text-[11px] text-ink-subtle">
                            {row.email}
                          </div>
                        </div>
                      </TableCell>
                      <TableCell className={mergeClasses(tableStyles.cell, 'min-w-[140px]')}>
                        <div className="flex min-w-0 flex-wrap gap-1">
                          {row.roles.map((r) => (
                            <Tag key={r} size="extra-small" appearance="outline" className="max-w-full">
                              {r}
                            </Tag>
                          ))}
                        </div>
                      </TableCell>
                      <TableCell
                        className={mergeClasses(tableStyles.cell, 'hidden min-w-[110px] md:table-cell')}
                      >
                        {row.desks.length > 0 ? (
                          <span className="break-words font-mono text-xs text-ink-secondary">
                            {row.desks.map((d) => d.code).join(', ')}
                          </span>
                        ) : (
                          <span className="text-xs text-ink-subtle">Global</span>
                        )}
                      </TableCell>
                      <TableCell className={mergeClasses(tableStyles.cell, 'min-w-[110px]')}>
                        <div className="flex flex-col items-start gap-0.5">
                          <span className="inline-flex items-center gap-1.5 whitespace-nowrap text-xs font-medium text-ink">
                            <span
                              aria-hidden="true"
                              className={`h-2 w-2 shrink-0 rounded-full ${STATUS_DOT_CLASS[row.status]}`}
                            />
                            {row.status}
                          </span>
                          {row.lockType === 'PERMANENT_ADMIN' && (
                            <span className="whitespace-nowrap text-[11px] font-medium text-status-danger-fg">
                              Admin Locked
                            </span>
                          )}
                          {row.lockType === 'TEMPORARY_BRUTE_FORCE' && (
                            <span className="whitespace-nowrap text-[11px] font-medium text-status-warning-fg">
                              Brute-Force Lock
                            </span>
                          )}
                          {row.mustChangePassword && (
                            <span className="whitespace-nowrap text-[11px] font-medium text-status-warning-fg">
                              Pwd Reset Req.
                            </span>
                          )}
                        </div>
                      </TableCell>
                      <TableCell
                        className={mergeClasses(
                          tableStyles.cell,
                          'hidden min-w-[165px] whitespace-nowrap text-right font-mono text-xs tabular-nums text-ink-muted md:table-cell',
                        )}
                      >
                        {row.lastLoginAtUtc ? formatUtcDateTime(row.lastLoginAtUtc) : 'Never'}
                      </TableCell>
                      <TableCell
                        className={mergeClasses(
                          tableStyles.cell,
                          'min-w-[175px] whitespace-nowrap text-right',
                        )}
                      >
                        <div className="inline-flex items-center justify-end gap-1">
                          <Button
                            variant="ghost"
                            size="small"
                            icon={canAdmin ? <Settings20Regular /> : <Eye20Regular />}
                            onClick={() => openUserDetail(row, 'overview')}
                          >
                            {canAdmin ? 'Manage' : 'Inspect'}
                          </Button>
                          {(canLockUser || canResetPassword) && row.userId !== user.userId && row.status !== 'DISABLED' && (
                            <Button
                              variant="ghost"
                              size="small"
                              icon={
                                row.status === 'LOCKED' ? (
                                  <LockOpen20Regular className="text-brand-fg" />
                                ) : (
                                  <LockClosed20Regular className="text-status-danger-fg" />
                                )
                              }
                              onClick={() => openUserDetail(row, 'security')}
                            >
                              {row.status === 'LOCKED' ? 'Unlock' : 'Lock / Reset'}
                            </Button>
                          )}
                        </div>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </div>

            <div className="mt-4 flex flex-wrap items-center justify-between gap-2 border-t border-stroke pt-3 text-xs text-ink-muted">
              <span className="tabular-nums">
                Page {userPage.page + 1} of {Math.max(1, userPage.totalPages)} (
                {userPage.totalElements} users)
              </span>
              <div className="flex gap-2">
                <Button
                  variant="secondary"
                  size="small"
                  icon={<ChevronLeft20Regular />}
                  disabled={page <= 0 || loading}
                  onClick={() => setPage((p) => Math.max(0, p - 1))}
                >
                  Previous
                </Button>
                <Button
                  variant="secondary"
                  size="small"
                  icon={<ChevronRight20Regular />}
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

      {showCreateModal && canCreateUser && (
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
          canUpdateUser={canUpdateUser}
          canAssignRoles={canAssignRoles}
          canLockUser={canLockUser}
          canResetPassword={canResetPassword}
          canViewAudit={canViewAudit}
          canViewSessions={canViewSessions}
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
