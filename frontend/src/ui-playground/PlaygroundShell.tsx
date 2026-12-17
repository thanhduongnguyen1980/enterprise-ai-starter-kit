import {
  Button as FluentButton,
  FluentProvider,
  makeStyles,
  mergeClasses,
  tokens,
  webLightTheme,
} from '@fluentui/react-components';
import { Dismiss20Regular, Navigation20Regular } from '@fluentui/react-icons';
import { useMemo, useState } from 'react';
import { Button } from '../components/ui/Button';
import { StatusBadge } from '../components/ui/StatusBadge';
import { useRouter } from '../routes/RouterContext';
import { CardSoupComparisonView } from './design-system/CardSoupComparisonView';
import { FluentPrimitivesView } from './design-system/FluentPrimitivesView';
import { TokensAndHairlinesView } from './design-system/TokensAndHairlinesView';
import { DataFilterToolbarLayoutView } from './layouts/DataFilterToolbarLayoutView';
import { SplitPaneMasterDetailView } from './layouts/SplitPaneMasterDetailView';
import { WorkspaceShellLayoutView } from './layouts/WorkspaceShellLayoutView';
import { AsyncStatesPlaygroundPage } from './pages/AsyncStatesPlaygroundPage';
import { DealCaptureInspectorPage } from './pages/DealCaptureInspectorPage';
import { FxSpotBlotterPage } from './pages/FxSpotBlotterPage';
import {
  getDefaultEntryId,
  PLAYGROUND_CATEGORIES,
  PLAYGROUND_ENTRIES,
  type PlaygroundEntry,
} from './registry';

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
    ':hover': {
      backgroundColor: tokens.colorNeutralBackground1,
    },
  },
  navIndicator: {
    backgroundColor: tokens.colorBrandBackground,
    borderRadius: tokens.borderRadiusCircular,
  },
});

function renderPlaygroundEntry(entryId: string) {
  switch (entryId) {
    case 'tokens-hairlines':
      return <TokensAndHairlinesView />;
    case 'card-soup-comparison':
      return <CardSoupComparisonView />;
    case 'fluent-primitives':
      return <FluentPrimitivesView />;
    case 'workspace-shell':
      return <WorkspaceShellLayoutView />;
    case 'split-pane-master-detail':
      return <SplitPaneMasterDetailView />;
    case 'data-filter-toolbar':
      return <DataFilterToolbarLayoutView />;
    case 'fx-spot-blotter':
      return <FxSpotBlotterPage />;
    case 'deal-capture-inspector':
      return <DealCaptureInspectorPage />;
    case 'async-states':
      return <AsyncStatesPlaygroundPage />;
    default:
      return <TokensAndHairlinesView />;
  }
}

export default function PlaygroundShell() {
  const styles = useStyles();
  const { navigate } = useRouter();
  const [selectedId, setSelectedId] = useState<string>(() => getDefaultEntryId());
  const [mobileNavOpen, setMobileNavOpen] = useState(false);

  const selectedEntry: PlaygroundEntry | undefined = useMemo(
    () => PLAYGROUND_ENTRIES.find((entry) => entry.id === selectedId) ?? PLAYGROUND_ENTRIES[0],
    [selectedId],
  );

  function handleSelect(id: string) {
    setSelectedId(id);
    setMobileNavOpen(false);
  }

  function renderNav() {
    return (
      <nav aria-label="UI Playground sections" className="divide-y divide-stroke">
        {PLAYGROUND_CATEGORIES.map((cat) => {
          const items = PLAYGROUND_ENTRIES.filter((entry) => entry.category === cat.id);
          return (
            <div key={cat.id} className="px-2.5 py-3">
              <div className="px-2 pb-1.5 text-xs font-semibold text-ink-muted">
                {cat.label}
              </div>
              <div className="flex flex-col gap-0.5">
                {items.map((item) => {
                  const active = item.id === selectedEntry?.id;
                  return (
                    <button
                      key={item.id}
                      type="button"
                      onClick={() => handleSelect(item.id)}
                      aria-current={active ? 'page' : undefined}
                      className={mergeClasses(
                        'relative flex w-full items-center px-3 py-2 text-left text-sm transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-ink',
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
                      {item.title}
                    </button>
                  );
                })}
              </div>
            </div>
          );
        })}
      </nav>
    );
  }

  return (
    <FluentProvider theme={webLightTheme}>
      <div className="flex min-h-screen flex-col bg-canvas text-ink">
        <header className="flex h-12 shrink-0 items-center justify-between gap-2 border-b border-stroke bg-surface-subtle px-3 sm:px-4">
          <div className="flex min-w-0 items-center gap-2 sm:gap-2.5">
            <span className="shrink-0 md:hidden">
              <FluentButton
                appearance="subtle"
                size="small"
                aria-label="Toggle playground navigation"
                aria-expanded={mobileNavOpen}
                icon={mobileNavOpen ? <Dismiss20Regular /> : <Navigation20Regular />}
                onClick={() => setMobileNavOpen((prev) => !prev)}
              />
            </span>
            <div className="flex min-w-0 items-center gap-2 sm:gap-2.5">
              <div
                className={`${styles.brandMark} flex h-7 w-7 shrink-0 items-center justify-center text-xs font-bold`}
              >
                UI
              </div>
              <span className="truncate text-sm font-semibold text-ink">TFX UI Playground</span>
              <span className="hidden sm:inline">
                <StatusBadge tone="info">DEV ONLY • ZERO PROD BUNDLE</StatusBadge>
              </span>
            </div>
          </div>

          <div className="flex shrink-0 items-center gap-2">
            {selectedEntry ? (
              <span className="hidden font-mono text-xs text-ink-muted lg:inline">
                {selectedEntry.ruleRefs.join(' | ')}
              </span>
            ) : null}
            <Button variant="secondary" size="small" onClick={() => navigate('/')}>
              Exit to App
            </Button>
          </div>
        </header>

        <div className="flex min-h-0 flex-1">
          <aside className="hidden w-64 shrink-0 flex-col border-r border-stroke bg-canvas md:flex">
            {renderNav()}
          </aside>

          {mobileNavOpen ? (
            <div className="fixed inset-0 z-40 flex md:hidden">
              <div
                className="fixed inset-0 bg-backdrop"
                aria-hidden="true"
                onClick={() => setMobileNavOpen(false)}
              />
              <aside className="relative z-50 flex w-64 max-w-[85vw] flex-col overflow-y-auto border-r border-stroke bg-canvas shadow-sm">
                <div className="flex h-12 items-center justify-between border-b border-stroke px-4">
                  <span className="text-xs font-semibold text-ink-muted">UI Reference</span>
                  <FluentButton
                    appearance="subtle"
                    size="small"
                    aria-label="Close playground navigation"
                    icon={<Dismiss20Regular />}
                    onClick={() => setMobileNavOpen(false)}
                  />
                </div>
                {renderNav()}
              </aside>
            </div>
          ) : null}

          <main className="min-w-0 flex-1 overflow-y-auto bg-surface px-4 py-5 md:px-8 md:py-6">
            {renderPlaygroundEntry(selectedEntry?.id ?? getDefaultEntryId())}
          </main>
        </div>
      </div>
    </FluentProvider>
  );
}
