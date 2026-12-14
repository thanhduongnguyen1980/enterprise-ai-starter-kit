import { useEffect, useState } from 'react';
import { Button } from '../components/ui/Button';
import { ChangePasswordForm } from '../features/auth/components/ChangePasswordForm';
import { LoginForm } from '../features/auth/components/LoginForm';
import { SessionPanel } from '../features/auth/components/SessionPanel';
import { useAuth } from '../features/auth/context/AuthProvider';
import type { ChangePasswordRequest, LoginRequest } from '../features/auth/types';
import { UserManagementPanel } from '../features/users/components/UserManagementPanel';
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
  const { user, logout, changePassword } = useAuth();
  const { pathname, navigate } = useRouter();
  const [signingOut, setSigningOut] = useState(false);

  const canReadUsers = user?.authorities.includes('USER_READ') ?? false;
  const mustChangePassword = user?.mustChangePassword ?? false;

  async function handleLogout() {
    setSigningOut(true);
    try {
      await logout();
      navigate('/login', { replace: true });
    } finally {
      setSigningOut(false);
    }
  }

  async function handleChangePassword(payload: ChangePasswordRequest) {
    await changePassword(payload);
    navigate('/login', { replace: true });
  }

  return (
    <div className="min-h-screen bg-slate-50">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-4 px-4 py-4 sm:px-6">
          <div className="flex items-center gap-6">
            <div className="flex items-center gap-3">
              <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-blue-700 text-sm font-bold text-white">
                TFX
              </div>
              <div>
                <h1 className="text-base font-bold text-slate-900">Treasury FX Engine</h1>
                <p className="text-xs text-slate-500">Institutional Session & Access Workspace</p>
              </div>
            </div>

            {!mustChangePassword && (
              <nav aria-label="Primary workspace navigation" className="flex items-center gap-1">
                <button
                  type="button"
                  onClick={() => navigate('/')}
                  className={`rounded-lg px-3 py-1.5 text-sm font-semibold transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600 ${
                    pathname === '/'
                      ? 'bg-blue-50 text-blue-800'
                      : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
                  }`}
                >
                  Sessions & Profile
                </button>
                {canReadUsers && (
                  <button
                    type="button"
                    onClick={() => navigate('/users')}
                    className={`rounded-lg px-3 py-1.5 text-sm font-semibold transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600 ${
                      pathname === '/users'
                        ? 'bg-blue-50 text-blue-800'
                        : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
                    }`}
                  >
                    User Management
                  </button>
                )}
                <button
                  type="button"
                  onClick={() => navigate('/change-password')}
                  className={`rounded-lg px-3 py-1.5 text-sm font-semibold transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600 ${
                    pathname === '/change-password'
                      ? 'bg-blue-50 text-blue-800'
                      : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
                  }`}
                >
                  Change Password
                </button>
              </nav>
            )}
          </div>

          <div className="flex items-center gap-3">
            {user && (
              <div className="hidden text-right sm:block">
                <div className="text-sm font-medium text-slate-900">{user.fullName}</div>
                <div className="text-xs text-slate-500">{user.roles.join(', ')}</div>
              </div>
            )}
            <Button variant="secondary" onClick={() => void handleLogout()} disabled={signingOut}>
              {signingOut ? 'Signing out...' : 'Sign out'}
            </Button>
          </div>
        </div>
      </header>

      <main className="mx-auto max-w-6xl px-4 py-8 sm:px-6">
        {user && mustChangePassword ? (
          <ChangePasswordForm
            username={user.username}
            mandatory
            onSubmit={handleChangePassword}
            onSignOut={handleLogout}
          />
        ) : pathname === '/users' ? (
          canReadUsers ? (
            <UserManagementPanel />
          ) : (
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
          )
        ) : pathname === '/change-password' && user ? (
          <ChangePasswordForm
            username={user.username}
            onSubmit={handleChangePassword}
            onCancel={() => navigate('/')}
          />
        ) : (
          <SessionPanel />
        )}
      </main>
    </div>
  );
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
