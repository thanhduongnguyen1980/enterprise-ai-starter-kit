import { apiFetch } from '../../../api/client';
import type {
  AdminUserDetail,
  AdminUserPage,
  AuditEventPage,
  CreateUserRequest,
  CreateUserResponse,
  DeskDetail,
  ListUsersParams,
  ResetUserPasswordResponse,
  RoleSummary,
  UpdateUserRequest,
  UpdateUserRolesRequest,
  UserSession,
  UserStatusActionRequest,
} from '../types';

export function listUsersApi(params: ListUsersParams = {}): Promise<AdminUserPage> {
  const search = new URLSearchParams();
  if (params.query?.trim()) {
    search.set('query', params.query.trim());
  }
  if (params.username?.trim()) {
    search.set('username', params.username.trim());
  }
  if (params.email?.trim()) {
    search.set('email', params.email.trim());
  }
  if (params.status) {
    search.set('status', params.status);
  }
  if (params.roleCode?.trim()) {
    search.set('roleCode', params.roleCode.trim());
  }
  if (params.deskId?.trim()) {
    search.set('deskId', params.deskId.trim());
  }
  if (params.sortBy) {
    search.set('sortBy', params.sortBy);
  }
  if (params.sortDir) {
    search.set('sortDir', params.sortDir);
  }
  if (params.page !== undefined) {
    search.set('page', String(params.page));
  }
  if (params.size !== undefined) {
    search.set('size', String(params.size));
  }
  const qs = search.toString();
  return apiFetch<AdminUserPage>(qs ? `/api/v1/users?${qs}` : '/api/v1/users', {
    method: 'GET',
  });
}

export function getUserApi(userId: string): Promise<AdminUserDetail> {
  return apiFetch<AdminUserDetail>(`/api/v1/users/${encodeURIComponent(userId)}`, {
    method: 'GET',
  });
}

export function createUserApi(payload: CreateUserRequest): Promise<CreateUserResponse> {
  return apiFetch<CreateUserResponse>('/api/v1/users', {
    method: 'POST',
    body: payload,
  });
}

export function updateUserApi(
  userId: string,
  payload: UpdateUserRequest,
): Promise<AdminUserDetail> {
  return apiFetch<AdminUserDetail>(`/api/v1/users/${encodeURIComponent(userId)}`, {
    method: 'PUT',
    body: payload,
  });
}

export function updateUserRolesApi(
  userId: string,
  payload: UpdateUserRolesRequest,
): Promise<AdminUserDetail> {
  return apiFetch<AdminUserDetail>(`/api/v1/users/${encodeURIComponent(userId)}/roles`, {
    method: 'PUT',
    body: payload,
  });
}

export function lockUserApi(
  userId: string,
  payload: UserStatusActionRequest,
): Promise<AdminUserDetail> {
  return apiFetch<AdminUserDetail>(`/api/v1/users/${encodeURIComponent(userId)}/lock`, {
    method: 'POST',
    body: payload,
  });
}

export function unlockUserApi(
  userId: string,
  payload: UserStatusActionRequest,
): Promise<AdminUserDetail> {
  return apiFetch<AdminUserDetail>(`/api/v1/users/${encodeURIComponent(userId)}/unlock`, {
    method: 'POST',
    body: payload,
  });
}

export function resetUserPasswordApi(
  userId: string,
  payload: UserStatusActionRequest,
): Promise<ResetUserPasswordResponse> {
  return apiFetch<ResetUserPasswordResponse>(
    `/api/v1/users/${encodeURIComponent(userId)}/reset-password`,
    {
      method: 'POST',
      body: payload,
    },
  );
}

export function listRolesApi(): Promise<RoleSummary[]> {
  return apiFetch<RoleSummary[]>('/api/v1/users/roles', {
    method: 'GET',
  });
}

export function listDesksApi(): Promise<DeskDetail[]> {
  return apiFetch<DeskDetail[]>('/api/v1/users/desks', {
    method: 'GET',
  });
}

export function listTargetUserSessionsApi(userId: string): Promise<UserSession[]> {
  return apiFetch<UserSession[]>(`/api/v1/users/${encodeURIComponent(userId)}/sessions`, {
    method: 'GET',
  });
}

export function listUserAuditEventsApi(
  userId: string,
  page = 0,
  size = 20,
): Promise<AuditEventPage> {
  const search = new URLSearchParams({
    resourceType: 'USER',
    resourceId: userId,
    page: String(page),
    size: String(size),
  });
  return apiFetch<AuditEventPage>(`/api/v1/audit-events?${search.toString()}`, {
    method: 'GET',
  });
}
