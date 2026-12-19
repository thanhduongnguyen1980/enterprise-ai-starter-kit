import { useAuth } from '../features/auth/context/AuthProvider';

/**
 * Consolidated navigation permissions hook.
 * Centralizes authority checks for navigation items and route access control.
 * Eliminates duplicate hasAuthority calls across AppLayout, AppRoutes, and ProtectedRoute.
 */
export function useNavigationPermissions() {
  const { hasAuthority, user, logout, changePassword } = useAuth();

  const canReadFxDeals = hasAuthority('FX_DEAL_READ') || hasAuthority('FX_DEAL_GLOBAL_READ');
  const canApproveFxDeals = hasAuthority('FX_DEAL_APPROVE');
  const canReadRefData = hasAuthority('REF_DATA_READ');
  const canReadLimits = hasAuthority('LIMIT_READ');
  const canReadUsers = hasAuthority('USER_READ');
  const canReadRoles = hasAuthority('ROLE_READ');
  const mustChangePassword = user?.mustChangePassword ?? false;

  return {
    canReadFxDeals,
    canApproveFxDeals,
    canReadRefData,
    canReadLimits,
    canReadUsers,
    canReadRoles,
    mustChangePassword,
    hasAuthority,
    user,
    logout,
    changePassword,
  };
}