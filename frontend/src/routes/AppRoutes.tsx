import { useEffect, useState } from 'react';
import { Button } from '../components/ui/Button';
import { LoginForm } from '../features/auth/components/LoginForm';
import { SessionPanel } from '../features/auth/components/SessionPanel';
import { useAuth } from '../features/auth/context/AuthProvider';
import type { LoginRequest } from '../features/auth/types';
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
    await login(credentials);
    navigate(consumeRedirectAfterLogin(), { replace: true });
  }

  return <LoginForm onSubmit={handleLogin} notice={sessionNotice} />;
}

function AuthenticatedWorkspace() {
  const { user, logout } = useAuth();
  const { navigate } = useRouter();
  const [signingOut, setSigningOut] = useState(false);

  async function handleLogout() {
    setSigningOut(true);
    try {
      await logout();
      navigate('/login', { replace: true });
    } finally {
      setSigningOut(false);
    }
  }

  return (
    <div className="min-h-screen bg-slate-50">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-5xl items-center justify-between gap-4 px-4 py-4 sm:px-6">
          <div className="flex items-center gap-3">
            <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-blue-700 text-sm font-bold text-white">
              TFX
            </div>
            <div>
              <h1 className="text-base font-bold text-slate-900">Treasury FX Engine</h1>
              <p className="text-xs text-slate-500">Institutional Session & Access Workspace</p>
            </div>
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

      <main className="mx-auto max-w-5xl px-4 py-8 sm:px-6">
        <SessionPanel />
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
