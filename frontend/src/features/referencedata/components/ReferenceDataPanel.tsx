import { Spinner, Tab, TabList, Tag, makeStyles } from '@fluentui/react-components';
import { ArrowClockwise20Regular } from '@fluentui/react-icons';
import { useState } from 'react';
import { Button } from '../../../components/ui/Button';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
import { PageHeader } from '../../../components/ui/PageHeader';
import { StatusBanner } from '../../../components/ui/StatusBanner';
import { useAuth } from '../../auth/context/AuthProvider';
import { useReferenceData } from '../api/useReferenceData';
import type { BookItem } from '../types';
import { BooksStpTable } from './BooksStpTable';
import { CounterpartiesTable } from './CounterpartiesTable';
import { CurrencyPairsTable } from './CurrencyPairsTable';
import { EditBookStpModal } from './EditBookStpModal';
import { HolidaysTable } from './HolidaysTable';

type RefDataTab = 'books' | 'pairs' | 'counterparties' | 'holidays';

const useStyles = makeStyles({
  tabList: {
    flexWrap: 'wrap',
  },
});

export function ReferenceDataPanel() {
  const styles = useStyles();
  const { hasAuthority } = useAuth();
  const canUpdateStp = hasAuthority('BOOK_STP_UPDATE');

  const {
    currencies,
    currencyPairs,
    books,
    holidays,
    counterpartiesPage,
    cptyQuery,
    loading,
    cptyLoading,
    error,
    reload,
    searchCounterparties,
    replaceBook,
  } = useReferenceData();

  const [activeTab, setActiveTab] = useState<RefDataTab>('books');
  const [editingBook, setEditingBook] = useState<BookItem | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);

  const stpEnabledCount = books.filter((b) => b.stpEnabled).length;

  function handleStpSaved(updated: BookItem) {
    setEditingBook(null);
    replaceBook(updated);
    setSuccessMessage(
      `Book ${updated.code} STP config saved (stpEnabled=${String(updated.stpEnabled)}, v${updated.version}).`,
    );
  }

  function handleTabSelect(value: unknown) {
    if (value === 'books' || value === 'pairs' || value === 'counterparties' || value === 'holidays') {
      setActiveTab(value);
    }
  }

  return (
    <div className="space-y-4">
      <PageHeader
        title={
          <span className="flex flex-wrap items-center gap-2">
            <span>Reference Data &amp; Book STP Config</span>
            {!canUpdateStp && (
              <Tag size="small" appearance="outline">
                Read-Only
              </Tag>
            )}
          </span>
        }
        subtitle="Master currencies, FX spot conventions, counterparties, holiday calendars, and desk-scoped Book STP policies (ADR-0003 / ADR-0008)."
        actions={
          <Button
            variant="secondary"
            size="small"
            icon={<ArrowClockwise20Regular />}
            onClick={() => void reload()}
            disabled={loading}
          >
            Refresh
          </Button>
        }
      />

      {/* Flat KPI Stat Strip */}
      <div className="grid grid-cols-2 divide-y divide-stroke border-b border-stroke bg-surface lg:grid-cols-4 lg:divide-x lg:divide-y-0">
        <div className="px-3 py-2.5">
          <div className="text-xs font-medium text-ink-muted">Accessible Books</div>
          <div className="mt-0.5 font-mono text-lg font-semibold tabular-nums text-ink">
            {books.length}
          </div>
        </div>
        <div className="px-3 py-2.5">
          <div className="text-xs font-medium text-ink-muted">STP Enabled Books</div>
          <div className="mt-0.5 font-mono text-lg font-semibold tabular-nums text-status-warning-fg">
            {stpEnabledCount}
          </div>
        </div>
        <div className="px-3 py-2.5">
          <div className="text-xs font-medium text-ink-muted">Active FX Pairs</div>
          <div className="mt-0.5 font-mono text-lg font-semibold tabular-nums text-ink">
            {currencyPairs.length}
          </div>
        </div>
        <div className="px-3 py-2.5">
          <div className="text-xs font-medium text-ink-muted">Holiday Entries</div>
          <div className="mt-0.5 font-mono text-lg font-semibold tabular-nums text-ink">
            {holidays.length}
          </div>
        </div>
      </div>

      {error && <ErrorBanner problem={error} />}

      {successMessage && (
        <StatusBanner tone="success" className="font-medium">
          {successMessage}
        </StatusBanner>
      )}

      <div className="border-b border-stroke">
        <TabList
          size="small"
          className={styles.tabList}
          selectedValue={activeTab}
          onTabSelect={(_ev, data) => handleTabSelect(data.value)}
        >
          <Tab value="books">Books &amp; STP Config ({books.length})</Tab>
          <Tab value="pairs">Currency Pairs ({currencyPairs.length})</Tab>
          <Tab value="counterparties">
            Counterparties ({counterpartiesPage.totalElements})
          </Tab>
          <Tab value="holidays">Currencies &amp; Holidays ({holidays.length})</Tab>
        </TabList>
      </div>

      {loading ? (
        <div
          role="status"
          className="flex items-center justify-center gap-2.5 py-12 text-sm text-ink-muted"
        >
          <Spinner size="small" aria-hidden="true" />
          <span>Loading reference data...</span>
        </div>
      ) : activeTab === 'books' ? (
        <BooksStpTable
          books={books}
          canUpdateStp={canUpdateStp}
          onConfigureStp={(book) => {
            setSuccessMessage(null);
            setEditingBook(book);
          }}
        />
      ) : activeTab === 'pairs' ? (
        <CurrencyPairsTable pairs={currencyPairs} />
      ) : activeTab === 'counterparties' ? (
        <CounterpartiesTable
          pageData={counterpartiesPage}
          initialQuery={cptyQuery}
          loading={cptyLoading}
          onSearch={searchCounterparties}
        />
      ) : (
        <HolidaysTable currencies={currencies} holidays={holidays} />
      )}

      {editingBook && (
        <EditBookStpModal
          book={editingBook}
          onSaved={handleStpSaved}
          onClose={() => setEditingBook(null)}
        />
      )}
    </div>
  );
}
