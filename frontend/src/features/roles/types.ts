import type { components } from '../../api/generated/tfx-v1';
import type { BadgeTone } from '../../components/ui/StatusBadge';

export type PermissionScope = components['schemas']['PermissionScope'];
export type PermissionPolicy = components['schemas']['PermissionPolicy'];
export type RoleStatus = components['schemas']['RoleStatus'];

export type PermissionItem = components['schemas']['PermissionResponse'];
export type RoleSummary = components['schemas']['RoleSummaryResponse'];
export type RoleDetail = components['schemas']['RoleDetailResponse'];

export type CreateRoleRequest = components['schemas']['CreateRoleRequest'];
export type UpdateRoleRequest = components['schemas']['UpdateRoleRequest'];
export type UpdateRolePermissionsRequest = components['schemas']['UpdateRolePermissionsRequest'];
export type UpdateRolePermissionsResponse = components['schemas']['UpdateRolePermissionsResponse'];

export const SYSTEM_ADMIN_REQUIRED_FLOOR: ReadonlySet<string> = new Set([
  'USER_READ',
  'USER_ROLE_ASSIGN',
  'ROLE_READ',
  'ROLE_PERMISSION_UPDATE',
  'AUDIT_READ',
]);

export const WRITE_ACTIONS: ReadonlySet<string> = new Set([
  'CREATE',
  'UPDATE',
  'DELETE',
  'APPROVE',
  'CANCEL',
]);

export function roleStatusBadgeTone(status: RoleStatus): BadgeTone {
  return status === 'ACTIVE' ? 'success' : 'neutral';
}

export function permissionPolicyLabel(policy: PermissionPolicy): string {
  switch (policy) {
    case 'LOCKED_CORE_ADMIN':
      return 'Locked Core Admin';
    case 'LOCKED_READ_ONLY':
      return 'Locked Read-Only';
    case 'MODIFIABLE_WITH_SOD':
      return 'Modifiable (SoD)';
    case 'CUSTOM':
      return 'Custom Role';
  }
}

export function permissionPolicyTone(policy: PermissionPolicy): BadgeTone {
  switch (policy) {
    case 'LOCKED_CORE_ADMIN':
      return 'danger';
    case 'LOCKED_READ_ONLY':
      return 'warning';
    case 'MODIFIABLE_WITH_SOD':
      return 'info';
    case 'CUSTOM':
      return 'neutral';
  }
}
