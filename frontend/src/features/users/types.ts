import type { components } from '../../api/generated/tfx-v1';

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
export type AuditEvent = components['schemas']['AuditEventResponse'];
export type AuditEventPage = components['schemas']['AuditEventPageResponse'];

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
