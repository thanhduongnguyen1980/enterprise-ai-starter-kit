import { useState, type ReactNode } from 'react';
import { Button } from '../components/ui/Button';
import { useAuth } from '../features/auth/context/AuthProvider';
import { useRouter } from './RouterContext';

export interface AppLayoutProps {
  children: ReactNode;
  onSignOut: () => Promise<void>;
}

export function AppLayout({ children, onSignOut }: AppLayoutProps) {
  const { user, hasAuthority } = useAuth();
  const { pathname, navigate } = useRouter();
  const [signingOut, setSigningOut] = useState(false);

  const canReadUsers = hasAuthority('USER_READ');
  const canReadRoles = hasAuthority('ROLE_READ');
  const mustChangePassword = user?.mustChangePassword ?? false;

  async function handleSignOutClick() {
    setSigningOut(true);
    try {
      await onSignOut();
    } finally {
      setSigningOut(false);
    }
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
                {canReadRoles && (
                  <button
                    type="button"
                    onClick={() => navigate('/roles')}
                    className={`rounded-lg px-3 py-1.5 text-sm font-semibold transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600 ${
                      pathname === '/roles'
                        ? 'bg-blue-50 text-blue-800'
                        : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
                    }`}
                  >
                    Roles & Permissions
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
            <Button variant="secondary" onClick={() => void handleSignOutClick()} disabled={signingOut}>
              {signingOut ? 'Signing out...' : 'Sign out'}
            </Button>
          </div>
        </div>
      </header>

      <main className="mx-auto max-w-6xl px-4 py-8 sm:px-6">{children}</main>
    </div>
  );
}
