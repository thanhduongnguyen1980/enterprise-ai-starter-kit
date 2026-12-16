import { useMemo, useState } from 'react';
import { FluentProvider, webLightTheme } from '@fluentui/react-components';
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
      <nav aria-label="UI Playground sections" className="divide-y divide-slate-200">
        {PLAYGROUND_CATEGORIES.map((cat) => {
          const items = PLAYGROUND_ENTRIES.filter((entry) => entry.category === cat.id);
          return (
            <div key={cat.id} className="py-3">
              <div className="px-4 pb-1.5 text-xs font-semibold uppercase tracking-wider text-slate-500">
                {cat.label}
              </div>
              <div className="flex flex-col">
                {items.map((item) => {
                  const active = item.id === selectedEntry?.id;
                  return (
                    <button
                      key={item.id}
                      type="button"
                      onClick={() => handleSelect(item.id)}
                      aria-current={active ? 'page' : undefined}
                      className={`flex w-full items-center border-l-2 px-4 py-2 text-left text-sm transition-colors ${
                        active
                          ? 'border-blue-700 bg-slate-200/60 font-semibold text-slate-900'
                          : 'border-transparent font-normal text-slate-600 hover:bg-slate-100 hover:text-slate-900'
                      }`}
                    >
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
      <div className="flex min-h-screen flex-col bg-white text-slate-900">
        <header className="flex h-12 shrink-0 items-center justify-between border-b border-slate-200 bg-white px-4">
          <div className="flex items-center gap-3">
            <button
              type="button"
              aria-label="Toggle playground navigation"
              aria-expanded={mobileNavOpen}
              onClick={() => setMobileNavOpen((prev) => !prev)}
              className="inline-flex h-8 w-8 items-center justify-center rounded text-slate-700 hover:bg-slate-100 md:hidden"
            >
              <span aria-hidden="true">{mobileNavOpen ? '✕' : '☰'}</span>
            </button>
            <div className="flex items-center gap-2.5">
              <div className="flex h-7 w-7 items-center justify-center rounded bg-blue-700 text-xs font-bold text-white">
                UI
              </div>
              <span className="text-sm font-semibold text-slate-900">TFX UI Playground</span>
              <StatusBadge tone="info">DEV ONLY • ZERO PROD BUNDLE</StatusBadge>
            </div>
          </div>

          <div className="flex items-center gap-2">
            {selectedEntry ? (
              <span className="hidden font-mono text-xs text-slate-500 lg:inline">
                {selectedEntry.ruleRefs.join(' | ')}
              </span>
            ) : null}
            <Button variant="secondary" onClick={() => navigate('/')}>
              Exit to App
            </Button>
          </div>
        </header>

        <div className="flex min-h-0 flex-1">
          <aside className="hidden w-64 shrink-0 flex-col border-r border-slate-200 bg-slate-50 md:flex">
            {renderNav()}
          </aside>

          {mobileNavOpen ? (
            <div className="fixed inset-0 z-40 flex md:hidden">
              <div
                className="fixed inset-0 bg-slate-900/40"
                aria-hidden="true"
                onClick={() => setMobileNavOpen(false)}
              />
              <aside className="relative z-50 flex w-64 max-w-[85vw] flex-col overflow-y-auto border-r border-slate-200 bg-slate-50 shadow-md">
                <div className="flex h-12 items-center justify-between border-b border-slate-200 px-4">
                  <span className="text-xs font-semibold uppercase tracking-wider text-slate-600">
                    UI Reference
                  </span>
                  <button
                    type="button"
                    aria-label="Close playground navigation"
                    onClick={() => setMobileNavOpen(false)}
                    className="inline-flex h-7 w-7 items-center justify-center rounded text-slate-600 hover:bg-slate-200/60"
                  >
                    ✕
                  </button>
                </div>
                {renderNav()}
              </aside>
            </div>
          ) : null}

          <main className="min-w-0 flex-1 overflow-y-auto bg-white px-4 py-5 md:px-8 md:py-6">
            {renderPlaygroundEntry(selectedEntry?.id ?? getDefaultEntryId())}
          </main>
        </div>
      </div>
    </FluentProvider>
  );
}
