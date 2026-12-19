import { Button as FluentButton, makeStyles, mergeClasses, tokens } from '@fluentui/react-components';
import {
  CurrencyDollarEuro20Regular,
  Database20Regular,
  Dismiss20Regular,
  Key20Regular,
  Navigation20Regular,
  PeopleTeam20Regular,
  PersonAccounts20Regular,
  ShieldCheckmark20Regular,
  ShieldKeyhole20Regular,
  SignOut20Regular,
} from '@fluentui/react-icons';
import { useState, type ReactNode } from 'react';
import { Button } from '../components/ui/Button';
import { PendingApprovalsBell } from '../features/fxdeals/components/PendingApprovalsBell';
import { useNavigationPermissions } from './useNavigationPermissions';
import { useRouter } from './RouterContext';

export interface AppLayoutProps {
  children: ReactNode;
  onSignOut: () => Promise<void>;
}

interface NavItem {
  path: string;
  label: string;
  icon: ReactNode;
}

const useStyles = makeStyles({
  header: {
    backgroundColor: tokens.colorNeutralBackground2,
    borderBottomColor: tokens.colorNeutralStroke2,
  },
  brandMark: {
    backgroundColor: tokens.colorBrandBackground,
    color: tokens.colorNeutralForegroundOnBrand,
    borderRadius: tokens.borderRadiusSmall,
  },
  rail: {
    backgroundColor: tokens.colorNeutralBackground3,
    borderRightColor: tokens.colorNeutralStroke2,
  },
  drawer: {
    backgroundColor: tokens.colorNeutralBackground3,
    borderRightColor: tokens.colorNeutralStroke2,
    boxShadow: tokens.shadow8,
  },
  navItem: {
    borderRadius: tokens.borderRadiusMedium,
    color: tokens.colorNeutralForeground2,
    ':hover': {
      backgroundColor: tokens.colorSubtleBackgroundHover,
      color: tokens.colorNeutralForeground1,
    },
  },
  navItemActive: {
    backgroundColor: tokens.colorNeutralBackground1,
    color: tokens.colorNeutralForeground1,
    fontWeight: tokens.fontWeightSemibold,
    ':hover': {
      backgroundColor: tokens.colorNeutralBackground1,
    },
  },
  navIndicator: {
    backgroundColor: tokens.colorBrandBackground,
    borderRadius: tokens.borderRadiusCircular,
  },
});

export function AppLayout({ children, onSignOut }: AppLayoutProps) {
  const styles = useStyles();
  const {
    canReadFxDeals,
    canApproveFxDeals,
    canReadRefData,
    canReadLimits,
    canReadUsers,
    canReadRoles,
    mustChangePassword,
    user,
  } = useNavigationPermissions();
  const { pathname, navigate } = useRouter();
  const [signingOut, setSigningOut] = useState(false);
  const [mobileNavOpen, setMobileNavOpen] = useState(false);

  const navItems: NavItem[] = [
    { path: '/', label: 'Sessions & Profile', icon: <PersonAccounts20Regular /> },
    ...(canReadFxDeals
      ? [{ path: '/fx-deals', label: 'FX Spot Deals', icon: <CurrencyDollarEuro20Regular /> }]
      : []),
    ...(canReadRefData
      ? [{ path: '/reference-data', label: 'Reference Data', icon: <Database20Regular /> }]
      : []),
    ...(canReadLimits
      ? [{ path: '/limits', label: 'Credit Limits', icon: <ShieldCheckmark20Regular /> }]
      : []),
    ...(canReadUsers
      ? [{ path: '/users', label: 'User Management', icon: <PeopleTeam20Regular /> }]
      : []),
    ...(canReadRoles
      ? [{ path: '/roles', label: 'Roles & Permissions', icon: <ShieldKeyhole20Regular /> }]
      : []),
    { path: '/change-password', label: 'Change Password', icon: <Key20Regular /> },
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
      <nav aria-label={ariaLabel} className="flex flex-col gap-0.5 px-2.5 py-3">
        {navItems.map((item) => {
          const active = pathname === item.path;
          return (
            <button
              key={item.path}
              type="button"
              onClick={() => handleNavigate(item.path)}
              aria-current={active ? 'page' : undefined}
              className={mergeClasses(
                'relative flex w-full items-center gap-2.5 px-3 py-2 text-left text-sm transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-ink',
                styles.navItem,
                active && styles.navItemActive,
              )}
            >
              {active && (
                <span
                  aria-hidden="true"
                  className={`${styles.navIndicator} absolute left-0 top-1.5 bottom-1.5 w-[3px]`}
                />
              )}
              <span
                aria-hidden="true"
                className={`shrink-0 ${active ? 'text-brand-fg' : 'text-ink-muted'}`}
              >
                {item.icon}
              </span>
              <span>{item.label}</span>
            </button>
          );
        })}
      </nav>
    );
  }

  return (
    <div className="flex min-h-screen flex-col bg-canvas text-ink">
      <header
        className={`${styles.header} flex h-12 shrink-0 items-center justify-between gap-2 border-b px-3 sm:px-4`}
      >
        <div className="flex min-w-0 items-center gap-2 sm:gap-2.5">
          {!mustChangePassword && (
            <span className="shrink-0 md:hidden">
              <FluentButton
                appearance="subtle"
                size="small"
                aria-label="Toggle navigation menu"
                aria-expanded={mobileNavOpen}
                icon={mobileNavOpen ? <Dismiss20Regular /> : <Navigation20Regular />}
                onClick={() => setMobileNavOpen((prev) => !prev)}
              />
            </span>
          )}
          <div className="flex min-w-0 items-center gap-2 sm:gap-2.5">
            <div
              className={`${styles.brandMark} flex h-7 w-7 shrink-0 items-center justify-center text-xs font-bold`}
            >
              TFX
            </div>
            <div className="flex min-w-0 items-baseline gap-2">
              <span className="truncate text-sm font-semibold text-ink">Treasury FX Engine</span>
              <span className="hidden shrink-0 text-xs text-ink-subtle lg:inline">
                Identity &amp; Workspace
              </span>
            </div>
          </div>
        </div>

        <div className="flex shrink-0 items-center gap-2 sm:gap-3">
          {canApproveFxDeals && !mustChangePassword && (
            <PendingApprovalsBell
              enabled={canApproveFxDeals && !mustChangePassword}
              onNavigatePendingQueue={() => navigate('/fx-deals?status=PENDING_APPROVAL')}
            />
          )}
          {user && (
            <div className="hidden text-right sm:block">
              <div className="text-xs font-semibold leading-tight text-ink">
                {user.fullName}
              </div>
              <div className="text-[11px] leading-tight text-ink-muted">
                {user.roles.join(', ')}
              </div>
            </div>
          )}
          <Button
            variant="ghost"
            size="small"
            icon={<SignOut20Regular />}
            onClick={() => void handleSignOutClick()}
            disabled={signingOut}
          >
            {signingOut ? 'Signing out...' : 'Sign out'}
          </Button>
        </div>
      </header>

      <div className="flex min-h-0 flex-1">
        {!mustChangePassword && (
          <aside className={`${styles.rail} hidden w-60 shrink-0 flex-col border-r md:flex`}>
            {renderNavItems('Primary workspace navigation')}
          </aside>
        )}

        {!mustChangePassword && mobileNavOpen && (
          <div className="fixed inset-0 z-40 flex md:hidden">
            <div
              className="fixed inset-0 bg-backdrop"
              aria-hidden="true"
              onClick={() => setMobileNavOpen(false)}
            />
            <aside className={`${styles.drawer} relative z-50 flex w-60 max-w-[80vw] flex-col overflow-y-auto border-r`}>
              <div className="flex h-12 items-center justify-between border-b border-stroke px-4">
                <span className="text-xs font-semibold text-ink-muted">Navigation</span>
                <FluentButton
                  appearance="subtle"
                  size="small"
                  aria-label="Close navigation menu"
                  icon={<Dismiss20Regular />}
                  onClick={() => setMobileNavOpen(false)}
                />
              </div>
              {renderNavItems('Mobile workspace navigation')}
            </aside>
          </div>
        )}

        <main className="min-w-0 flex-1 overflow-y-auto bg-surface px-4 py-5 md:px-8 md:py-6">
          {children}
        </main>
      </div>
    </div>
  );
}
