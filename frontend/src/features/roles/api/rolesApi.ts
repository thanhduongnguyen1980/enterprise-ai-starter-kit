import { apiFetch } from '../../../api/client';
import type {
  CreateRoleRequest,
  PermissionItem,
  RoleDetail,
  RoleStatus,
  RoleSummary,
  UpdateRolePermissionsRequest,
  UpdateRolePermissionsResponse,
  UpdateRoleRequest,
} from '../types';

export function listPermissionsApi(includeInactive = false): Promise<PermissionItem[]> {
  const qs = includeInactive ? '?includeInactive=true' : '';
  return apiFetch<PermissionItem[]>(`/api/v1/permissions${qs}`, { method: 'GET' });
}

export function listDynamicRolesApi(status?: RoleStatus): Promise<RoleSummary[]> {
  const qs = status ? `?status=${encodeURIComponent(status)}` : '';
  return apiFetch<RoleSummary[]>(`/api/v1/roles${qs}`, { method: 'GET' });
}

export function getRoleApi(roleId: string): Promise<RoleDetail> {
  return apiFetch<RoleDetail>(`/api/v1/roles/${encodeURIComponent(roleId)}`, { method: 'GET' });
}

export function createRoleApi(payload: CreateRoleRequest): Promise<RoleDetail> {
  return apiFetch<RoleDetail>('/api/v1/roles', {
    method: 'POST',
    body: payload,
  });
}

export function updateRoleApi(roleId: string, payload: UpdateRoleRequest): Promise<RoleDetail> {
  return apiFetch<RoleDetail>(`/api/v1/roles/${encodeURIComponent(roleId)}`, {
    method: 'PUT',
    body: payload,
  });
}

export function updateRolePermissionsApi(
  roleId: string,
  payload: UpdateRolePermissionsRequest,
): Promise<UpdateRolePermissionsResponse> {
  return apiFetch<UpdateRolePermissionsResponse>(
    `/api/v1/roles/${encodeURIComponent(roleId)}/permissions`,
    {
      method: 'PUT',
      body: payload,
    },
  );
}

export function deleteRoleApi(
  roleId: string,
  expectedVersion: number,
  reason: string,
): Promise<void> {
  const params = new URLSearchParams({
    expectedVersion: String(expectedVersion),
    reason: reason.trim(),
  });
  return apiFetch<void>(`/api/v1/roles/${encodeURIComponent(roleId)}?${params.toString()}`, {
    method: 'DELETE',
  });
}
