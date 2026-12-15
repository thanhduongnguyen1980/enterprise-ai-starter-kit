import { useEffect } from 'react';
import { Button } from '../components/ui/Button';
import { ChangePasswordForm } from '../features/auth/components/ChangePasswordForm';
import { LoginForm } from '../features/auth/components/LoginForm';
import { SessionPanel } from '../features/auth/components/SessionPanel';
import { useAuth } from '../features/auth/context/AuthProvider';
import type { ChangePasswordRequest, LoginRequest } from '../features/auth/types';
import { RoleManagementPanel } from '../features/roles/components/RoleManagementPanel';
import { UserManagementPanel } from '../features/users/components/UserManagementPanel';
import { AppLayout } from './AppLayout';
import { ProtectedRoute } from './ProtectedRoute';
import { useRouter } from './RouterContext';

function LoginPage() {
  const { status, login, sessionNotice } = useAuth();
  const { navigate, consumeRedirectAfterLogin } = useRouter();

  useEffect(() => {
    if (status === 'authenticated') {
      navigate(consumeRedirectAfterLogin(), { replace: true });
    }
  }, [status, navigate, consumeRedirectAfterLogin]);

  if (status === 'initializing') {
    return (
      <div
        role="status"
        className="flex min-h-screen items-center justify-center bg-slate-100 text-sm text-slate-600"
      >
        Checking session...
      </div>
    );
  }

  if (status === 'authenticated') {
    return null;
  }

  async function handleLogin(credentials: LoginRequest) {
    const result = await login(credentials);
    if (result.user.mustChangePassword) {
      navigate('/change-password', { replace: true });
      return;
    }
    navigate(consumeRedirectAfterLogin(), { replace: true });
  }

  return <LoginForm onSubmit={handleLogin} notice={sessionNotice} />;
}

function AuthenticatedWorkspace() {
  const { user, hasAuthority, logout, changePassword } = useAuth();
  const { pathname, navigate } = useRouter();

  const canReadUsers = hasAuthority('USER_READ');
  const canReadRoles = hasAuthority('ROLE_READ');
  const mustChangePassword = user?.mustChangePassword ?? false;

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

    if (pathname === '/users') {
      if (canReadUsers) {
        return <UserManagementPanel />;
      }
      return (
        <section
          role="alert"
          className="rounded-xl border border-red-200 bg-red-50 p-6 text-sm text-red-900"
        >
          <h2 className="text-base font-bold text-red-950">Access Denied</h2>
          <p className="mt-1">
            You do not have <code className="font-mono">USER_READ</code> authority to view User
            Management.
          </p>
          <div className="mt-4">
            <Button variant="secondary" onClick={() => navigate('/')}>
              Return to Sessions & Profile
            </Button>
          </div>
        </section>
      );
    }

    if (pathname === '/roles') {
      if (canReadRoles) {
        return <RoleManagementPanel />;
      }
      return (
        <section
          role="alert"
          className="rounded-xl border border-red-200 bg-red-50 p-6 text-sm text-red-900"
        >
          <h2 className="text-base font-bold text-red-950">Access Denied</h2>
          <p className="mt-1">
            You do not have <code className="font-mono">ROLE_READ</code> authority to view Roles
            &amp; Permissions.
          </p>
          <div className="mt-4">
            <Button variant="secondary" onClick={() => navigate('/')}>
              Return to Sessions &amp; Profile
            </Button>
          </div>
        </section>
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

export function AppRoutes() {
  const { pathname } = useRouter();

  if (pathname === '/login') {
    return <LoginPage />;
  }

  return (
    <ProtectedRoute>
      <AuthenticatedWorkspace />
    </ProtectedRoute>
  );
}
