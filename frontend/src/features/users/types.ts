import type { components } from '../../api/generated/tfx-v1';
import type { BadgeTone } from '../../components/ui/StatusBadge';

export type UserStatus = components['schemas']['UserStatus'];
export type UserLockType = components['schemas']['UserLockType'];
export type UserSortField = components['schemas']['UserSortField'];
export type SortDirection = components['schemas']['SortDirection'];

export type RoleSummary = components['schemas']['RoleSummaryResponse'];
export type DeskDetail = components['schemas']['DeskDetailResponse'];
export type AdminUserSummary = components['schemas']['AdminUserSummaryResponse'];
export type AdminUserDetail = components['schemas']['AdminUserDetailResponse'];
export type AdminUserPage = components['schemas']['AdminUserPageResponse'];

export type CreateUserRequest = components['schemas']['CreateUserRequest'];
export type CreateUserResponse = components['schemas']['CreateUserResponse'];
export type UpdateUserRequest = components['schemas']['UpdateUserRequest'];
export type UpdateUserRolesRequest = components['schemas']['UpdateUserRolesRequest'];
export type UserStatusActionRequest = components['schemas']['UserStatusActionRequest'];
export type ResetUserPasswordResponse = components['schemas']['ResetUserPasswordResponse'];

export type UserSession = components['schemas']['UserSessionResponse'];

export interface ListUsersParams {
  query?: string;
  username?: string;
  email?: string;
  status?: UserStatus | '';
  roleCode?: string;
  deskId?: string;
  sortBy?: UserSortField;
  sortDir?: SortDirection;
  page?: number;
  size?: number;
}

export interface OneTimeCredentialNotice {
  username: string;
  temporaryPassword: string;
  expiresAtUtc: string;
  context: 'CREATED' | 'PASSWORD_RESET';
  revokedSessionsCount?: number;
}

export const FRONT_OFFICE_ROLES: ReadonlySet<string> = new Set(['FO_TRADER', 'FO_SUPERVISOR']);

const VALID_USER_STATUSES: ReadonlySet<string> = new Set<UserStatus>(['ACTIVE', 'LOCKED', 'DISABLED']);
const VALID_SORT_FIELDS: ReadonlySet<string> = new Set<UserSortField>([
  'createdAtUtc',
  'updatedAtUtc',
  'username',
  'fullName',
  'status',
  'lastLoginAtUtc',
]);
const VALID_SORT_DIRECTIONS: ReadonlySet<string> = new Set<SortDirection>(['ASC', 'DESC']);

export function parseUserStatusFilter(raw: string): UserStatus | '' {
  if (raw === '') {
    return '';
  }
  return VALID_USER_STATUSES.has(raw) ? (raw as UserStatus) : '';
}

export function parseUserSortOption(raw: string): { sortBy: UserSortField; sortDir: SortDirection } {
  const [rawField = '', rawDir = ''] = raw.split(':');
  const sortBy: UserSortField = VALID_SORT_FIELDS.has(rawField)
    ? (rawField as UserSortField)
    : 'createdAtUtc';
  const sortDir: SortDirection = VALID_SORT_DIRECTIONS.has(rawDir)
    ? (rawDir as SortDirection)
    : 'DESC';
  return { sortBy, sortDir };
}

export function userStatusBadgeTone(status: UserStatus): BadgeTone {
  switch (status) {
    case 'ACTIVE':
      return 'success';
    case 'LOCKED':
      return 'danger';
    case 'DISABLED':
      return 'neutral';
  }
}
