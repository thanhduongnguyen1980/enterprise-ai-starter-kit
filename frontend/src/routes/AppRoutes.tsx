import { lazy, Suspense, useEffect } from 'react';
import { Button } from '../components/ui/Button';
import { StatusBanner } from '../components/ui/StatusBanner';
import { ChangePasswordForm } from '../features/auth/components/ChangePasswordForm';
import { LoginForm } from '../features/auth/components/LoginForm';
import { SessionPanel } from '../features/auth/components/SessionPanel';
import { useAuth } from '../features/auth/context/AuthProvider';
import { useNavigationPermissions } from './useNavigationPermissions';
import { FxDealsPanel } from '../features/fxdeals/components/FxDealsPanel';
import { isTradeLifecycleStatus } from '../features/fxdeals/types';
import { LimitsPanel } from '../features/limits/components/LimitsPanel';
import { ReferenceDataPanel } from '../features/referencedata/components/ReferenceDataPanel';
import { RoleManagementPanel } from '../features/roles/components/RoleManagementPanel';
import { UserManagementPanel } from '../features/users/components/UserManagementPanel';
import { AppLayout } from './AppLayout';
import { ProtectedRoute } from './ProtectedRoute';
import { useRouter } from './RouterContext';
import type { ChangePasswordRequest, LoginRequest } from '../features/auth/types';

function LoginPage() {
  const { status, login, sessionNotice } = useAuth();
  const { navigate, consumeRedirectAfterLogin } = useRouter();

  useEffect(() => {
    if (status === 'authenticated') {
      navigate(consumeRedirectAfterLogin(), { replace: true });
    }
  }, [status, navigate, consumeRedirectAfterLogin]);

  if (status === 'authenticated') {
    return null;
  }

  const effectiveNotice =
    status === 'initializing'
      ? 'Authenticating user with the backend server. Please wait a moment or sign in below.'
      : sessionNotice;

  async function handleLogin(credentials: LoginRequest) {
    const result = await login(credentials);
    if (result.user.mustChangePassword) {
      navigate('/change-password', { replace: true });
      return;
    }
    navigate(consumeRedirectAfterLogin(), { replace: true });
  }

  return <LoginForm onSubmit={handleLogin} notice={effectiveNotice} />;
}

function AuthenticatedWorkspace() {
  const {
    user,
    canReadFxDeals,
    canReadRefData,
    canReadLimits,
    canReadUsers,
    canReadRoles,
    logout,
    changePassword,
    mustChangePassword,
  } = useNavigationPermissions();
  const { pathname, search, navigate } = useRouter();

  async function handleLogout() {
    await logout();
    navigate('/login', { replace: true });
  }

  async function handleChangePassword(payload: ChangePasswordRequest) {
    await changePassword(payload);
    navigate('/login', { replace: true });
  }

  function renderActiveRoute() {
    if (user && mustChangePassword) {
      return (
        <ChangePasswordForm
          username={user.username}
          mandatory
          onSubmit={handleChangePassword}
          onSignOut={handleLogout}
        />
      );
    }

    // Sessions panel at root path - own sessions allowed, cross-user sessions require SESSION_GLOBAL_READ
    if (pathname === '/') {
      // SessionPanel handles its own authorization internally for cross-user access
      return <SessionPanel />;
    }

    if (pathname === '/fx-deals') {
      if (canReadFxDeals) {
        const rawStatus = new URLSearchParams(search).get('status');
        const initialStatus =
          rawStatus && isTradeLifecycleStatus(rawStatus) ? rawStatus : undefined;
        return <FxDealsPanel initialStatus={initialStatus} />;
      }
      return (
        <StatusBanner tone="danger" role="alert">
          <h2 className="text-base font-semibold text-ink">Access Denied</h2>
          <p className="mt-1 text-ink-secondary">
            You do not have <code className="font-mono">FX_DEAL_READ</code> or{' '}
            <code className="font-mono">FX_DEAL_GLOBAL_READ</code> authority to view FX Spot Deals.
          </p>
          <div className="mt-4">
            <Button variant="secondary" onClick={() => navigate('/')}>
              Return to Sessions &amp; Profile
            </Button>
          </div>
        </StatusBanner>
      );
    }

    if (pathname === '/reference-data') {
      if (canReadRefData) {
        return <ReferenceDataPanel />;
      }
      return (
        <StatusBanner tone="danger" role="alert">
          <h2 className="text-base font-semibold text-ink">Access Denied</h2>
          <p className="mt-1 text-ink-secondary">
            You do not have <code className="font-mono">REF_DATA_READ</code> authority to view
            Reference Data.
          </p>
          <div className="mt-4">
            <Button variant="secondary" onClick={() => navigate('/')}>
              Return to Sessions &amp; Profile
            </Button>
          </div>
        </StatusBanner>
      );
    }

    if (pathname === '/limits') {
      if (canReadLimits) {
        return <LimitsPanel />;
      }
      return (
        <StatusBanner tone="danger" role="alert">
          <h2 className="text-base font-semibold text-ink">Access Denied</h2>
          <p className="mt-1 text-ink-secondary">
            You do not have <code className="font-mono">LIMIT_READ</code> authority to view
            Counterparty Credit Limits.
          </p>
          <div className="mt-4">
            <Button variant="secondary" onClick={() => navigate('/')}>
              Return to Sessions &amp; Profile
            </Button>
          </div>
        </StatusBanner>
      );
    }

    if (pathname === '/users') {
      if (canReadUsers) {
        return <UserManagementPanel />;
      }
      return (
        <StatusBanner tone="danger" role="alert">
          <h2 className="text-base font-semibold text-ink">Access Denied</h2>
          <p className="mt-1 text-ink-secondary">
            You do not have <code className="font-mono">USER_READ</code> authority to view User
            Management.
          </p>
          <div className="mt-4">
            <Button variant="secondary" onClick={() => navigate('/')}>
              Return to Sessions & Profile
            </Button>
          </div>
        </StatusBanner>
      );
    }

    if (pathname === '/roles') {
      if (canReadRoles) {
        return <RoleManagementPanel />;
      }
      return (
        <StatusBanner tone="danger" role="alert">
          <h2 className="text-base font-semibold text-ink">Access Denied</h2>
          <p className="mt-1 text-ink-secondary">
            You do not have <code className="font-mono">ROLE_READ</code> authority to view Roles
            &amp; Permissions.
          </p>
          <div className="mt-4">
            <Button variant="secondary" onClick={() => navigate('/')}>
              Return to Sessions &amp; Profile
            </Button>
          </div>
        </StatusBanner>
      );
    }

    if (pathname === '/change-password' && user) {
      return (
        <ChangePasswordForm
          username={user.username}
          onSubmit={handleChangePassword}
          onCancel={() => navigate('/')}
        />
      );
    }

    return <SessionPanel />;
  }

  return <AppLayout onSignOut={handleLogout}>{renderActiveRoute()}</AppLayout>;
}

const LazyPlaygroundShell = import.meta.env.DEV
  ? lazy(() => import('../ui-playground/PlaygroundShell'))
  : null;

function isPlaygroundPath(pathname: string): boolean {
  return pathname === '/ui-playground' || pathname.startsWith('/ui-playground/');
}

export function AppRoutes() {
  const { pathname } = useRouter();

  if (import.meta.env.DEV && LazyPlaygroundShell && isPlaygroundPath(pathname)) {
    return (
      <Suspense
        fallback={
          <div
            role="status"
            className="flex min-h-screen items-center justify-center bg-canvas text-sm text-ink-muted"
          >
            Loading UI Playground...
          </div>
        }
      >
        <LazyPlaygroundShell />
      </Suspense>
    );
  }

  if (pathname === '/login') {
    return <LoginPage />;
  }

  return (
    <ProtectedRoute>
      <AuthenticatedWorkspace />
    </ProtectedRoute>
  );
}
