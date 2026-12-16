import { useState, type ReactNode } from 'react';
import { Button } from '../components/ui/Button';
import { useAuth } from '../features/auth/context/AuthProvider';
import { useRouter } from './RouterContext';

export interface AppLayoutProps {
  children: ReactNode;
  onSignOut: () => Promise<void>;
}

interface NavItem {
  path: string;
  label: string;
}

export function AppLayout({ children, onSignOut }: AppLayoutProps) {
  const { user, hasAuthority } = useAuth();
  const { pathname, navigate } = useRouter();
  const [signingOut, setSigningOut] = useState(false);
  const [mobileNavOpen, setMobileNavOpen] = useState(false);

  const canReadUsers = hasAuthority('USER_READ');
  const canReadRoles = hasAuthority('ROLE_READ');
  const mustChangePassword = user?.mustChangePassword ?? false;

  const navItems: NavItem[] = [
    { path: '/', label: 'Sessions & Profile' },
    ...(canReadUsers ? [{ path: '/users', label: 'User Management' }] : []),
    ...(canReadRoles ? [{ path: '/roles', label: 'Roles & Permissions' }] : []),
    { path: '/change-password', label: 'Change Password' },
  ];

  async function handleSignOutClick() {
    setSigningOut(true);
    try {
      await onSignOut();
    } finally {
      setSigningOut(false);
    }
  }

  function handleNavigate(path: string) {
    navigate(path);
    setMobileNavOpen(false);
  }

  function renderNavItems(ariaLabel: string) {
    return (
      <nav aria-label={ariaLabel} className="flex flex-col py-2">
        {navItems.map((item) => {
          const active = pathname === item.path;
          return (
            <button
              key={item.path}
              type="button"
              onClick={() => handleNavigate(item.path)}
              aria-current={active ? 'page' : undefined}
              className={`flex w-full items-center border-l-2 px-4 py-2 text-left text-sm transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-blue-700 ${
                active
                  ? 'border-blue-700 bg-slate-200/60 font-semibold text-slate-900'
                  : 'border-transparent font-normal text-slate-600 hover:bg-slate-100 hover:text-slate-900'
              }`}
            >
              {item.label}
            </button>
          );
        })}
      </nav>
    );
  }

  return (
    <div className="flex min-h-screen flex-col bg-white">
      <header className="flex h-12 shrink-0 items-center justify-between border-b border-slate-200 bg-white px-4">
        <div className="flex items-center gap-3">
          {!mustChangePassword && (
            <button
              type="button"
              aria-label="Toggle navigation menu"
              aria-expanded={mobileNavOpen}
              onClick={() => setMobileNavOpen((prev) => !prev)}
              className="inline-flex h-8 w-8 items-center justify-center rounded text-slate-700 hover:bg-slate-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-700 md:hidden"
            >
              <span aria-hidden="true" className="text-base leading-none">
                {mobileNavOpen ? '✕' : '☰'}
              </span>
            </button>
          )}
          <div className="flex items-center gap-2.5">
            <div className="flex h-7 w-7 items-center justify-center rounded bg-blue-700 text-xs font-bold text-white">
              TFX
            </div>
            <div className="flex items-baseline gap-2">
              <span className="text-sm font-semibold text-slate-900">Treasury FX Engine</span>
              <span className="hidden text-xs text-slate-400 lg:inline">
                Session &amp; Access Workspace
              </span>
            </div>
          </div>
        </div>

        <div className="flex items-center gap-3">
          {user && (
            <div className="hidden text-right sm:block">
              <div className="text-xs font-semibold leading-tight text-slate-900">
                {user.fullName}
              </div>
              <div className="text-[11px] leading-tight text-slate-600">
                {user.roles.join(', ')}
              </div>
            </div>
          )}
          <Button variant="secondary" onClick={() => void handleSignOutClick()} disabled={signingOut}>
            {signingOut ? 'Signing out...' : 'Sign out'}
          </Button>
        </div>
      </header>

      <div className="flex min-h-0 flex-1">
        {!mustChangePassword && (
          <aside className="hidden w-60 shrink-0 flex-col border-r border-slate-200 bg-slate-50 md:flex">
            {renderNavItems('Primary workspace navigation')}
          </aside>
        )}

        {!mustChangePassword && mobileNavOpen && (
          <div className="fixed inset-0 z-40 flex md:hidden">
            <div
              className="fixed inset-0 bg-slate-900/40"
              aria-hidden="true"
              onClick={() => setMobileNavOpen(false)}
            />
            <aside className="relative z-50 flex w-60 max-w-[80vw] flex-col border-r border-slate-200 bg-slate-50 shadow-md">
              <div className="flex h-12 items-center justify-between border-b border-slate-200 px-4">
                <span className="text-xs font-semibold uppercase tracking-wider text-slate-600">
                  Navigation
                </span>
                <button
                  type="button"
                  aria-label="Close navigation menu"
                  onClick={() => setMobileNavOpen(false)}
                  className="inline-flex h-7 w-7 items-center justify-center rounded text-slate-600 hover:bg-slate-200/60"
                >
                  ✕
                </button>
              </div>
              {renderNavItems('Mobile workspace navigation')}
            </aside>
          </div>
        )}

        <main className="min-w-0 flex-1 overflow-y-auto bg-white px-4 py-5 md:px-8 md:py-6">
          {children}
        </main>
      </div>
    </div>
  );
}
