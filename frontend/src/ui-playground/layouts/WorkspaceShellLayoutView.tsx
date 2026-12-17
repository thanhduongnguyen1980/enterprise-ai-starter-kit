import { makeStyles, mergeClasses, tokens } from '@fluentui/react-components';
import { useState } from 'react';
import { PageHeader } from '../../components/ui/PageHeader';
import { StatusBadge } from '../../components/ui/StatusBadge';

const useStyles = makeStyles({
  brandMark: {
    backgroundColor: tokens.colorBrandBackground,
    color: tokens.colorNeutralForegroundOnBrand,
    borderRadius: tokens.borderRadiusSmall,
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
  },
  navIndicator: {
    backgroundColor: tokens.colorBrandBackground,
    borderRadius: tokens.borderRadiusCircular,
  },
});

const MOCK_NAV = [
  { id: 'overview', label: 'FX Deal Blotter', badge: '14' },
  { id: 'capture', label: 'Deal Capture', badge: null },
  { id: 'books', label: 'Books & STP Policy', badge: null },
  { id: 'audit', label: 'Audit Trail', badge: null },
] as const;

export function WorkspaceShellLayoutView() {
  const styles = useStyles();
  const [activeId, setActiveId] = useState<string>('overview');

  return (
    <div className="space-y-6">
      <PageHeader
        title="Workspace App Shell Layout"
        subtitle="Reference blueprint matching src/routes/AppLayout.tsx: h-12 Header + w-60 bg-canvas Left Rail + flat white bg-surface main."
      />

      <div className="border border-stroke bg-surface">
        {/* Top Header */}
        <div className="flex h-12 items-center justify-between border-b border-stroke bg-surface-subtle px-4">
          <div className="flex items-center gap-2.5">
            <div
              className={`${styles.brandMark} flex h-7 w-7 items-center justify-center text-xs font-bold`}
            >
              TFX
            </div>
            <span className="text-sm font-semibold text-ink">Treasury FX Engine</span>
            <span className="hidden text-xs text-ink-subtle sm:inline">Desk: FX_HCM</span>
          </div>
          <div className="flex items-center gap-3">
            <StatusBadge tone="neutral">FO_TRADER</StatusBadge>
            <span className="text-xs font-medium text-ink-secondary">trader_hcm01</span>
          </div>
        </div>

        {/* Body */}
        <div className="flex min-h-[280px] flex-col md:flex-row">
          <div className="w-full shrink-0 border-b border-stroke bg-canvas md:w-60 md:border-b-0 md:border-r">
            <nav aria-label="Sample shell navigation" className="flex flex-col gap-0.5 px-2.5 py-3">
              {MOCK_NAV.map((item) => {
                const active = item.id === activeId;
                return (
                  <button
                    key={item.id}
                    type="button"
                    onClick={() => setActiveId(item.id)}
                    className={mergeClasses(
                      'relative flex w-full items-center justify-between px-3 py-2 text-left text-sm transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-ink',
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
                    <span>{item.label}</span>
                    {item.badge ? (
                      <span className="font-mono text-xs tabular-nums text-ink-muted">
                        {item.badge}
                      </span>
                    ) : null}
                  </button>
                );
              })}
            </nav>
          </div>

          <div className="min-w-0 flex-1 bg-surface p-6">
            <div className="border-b border-stroke pb-3">
              <h3 className="text-base font-semibold text-ink">
                Active Region: {MOCK_NAV.find((n) => n.id === activeId)?.label}
              </h3>
              <p className="mt-1 text-xs text-ink-muted">
                Left rail uses bg-canvas + 1px border-r border-stroke; active item uses
                border-l-2 border-brand + bg-surface.
              </p>
            </div>
            <div className="mt-4 text-sm text-ink-secondary">
              Main workspace canvas uses <code className="font-mono">bg-surface</code> with{' '}
              <code className="font-mono">px-4 py-5 md:px-8 md:py-6</code> padding and zero boxed
              wrappers.
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
