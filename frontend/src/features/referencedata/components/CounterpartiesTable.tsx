import {
  Input as FluentInput,
  Spinner,
  Table,
  TableBody,
  TableCell,
  TableHeader,
  TableHeaderCell,
  TableRow,
  Tag,
  mergeClasses,
} from '@fluentui/react-components';
import { Add20Regular, Search20Regular, Settings20Regular } from '@fluentui/react-icons';
import { useState, type FormEvent } from 'react';
import { Button } from '../../../components/ui/Button';
import { CommandBar } from '../../../components/ui/CommandBar';
import { useFlatTableStyles } from '../../../components/ui/flatTableStyles';
import { StatusBadge } from '../../../components/ui/StatusBadge';
import type { CounterpartyItem, CounterpartyPage } from '../types';

export interface CounterpartiesTableProps {
  pageData: CounterpartyPage;
  initialQuery: string;
  loading: boolean;
  canCreate: boolean;
  canUpdate: boolean;
  onSearch: (query: string, page: number) => Promise<void>;
  onCreateCounterparty: () => void;
  onEditCounterparty: (counterparty: CounterpartyItem) => void;
}

export function CounterpartiesTable({
  pageData,
  initialQuery,
  loading,
  canCreate,
  canUpdate,
  onSearch,
  onCreateCounterparty,
  onEditCounterparty,
}: CounterpartiesTableProps) {
  const tableStyles = useFlatTableStyles();
  const [queryInput, setQueryInput] = useState(initialQuery);

  function handleSearchSubmit(event: FormEvent) {
    event.preventDefault();
    void onSearch(queryInput, 0);
  }

  return (
    <div className="space-y-3">
      <form onSubmit={handleSearchSubmit}>
        <CommandBar>
          <label htmlFor="cpty-search-input" className="sr-only">
            Search counterparties
          </label>
          <FluentInput
            id="cpty-search-input"
            size="small"
            value={queryInput}
            placeholder="Filter by code or legal name..."
            contentBefore={<Search20Regular />}
            onChange={(_ev, data) => setQueryInput(data.value)}
          />
          <Button type="submit" variant="secondary" size="small" disabled={loading}>
            Search
          </Button>
          {queryInput.length > 0 && (
            <Button
              variant="ghost"
              size="small"
              disabled={loading}
              onClick={() => {
                setQueryInput('');
                void onSearch('', 0);
              }}
            >
              Clear
            </Button>
          )}
          <span className="ml-auto text-xs tabular-nums text-ink-muted">
            {pageData.totalElements} counterparties
          </span>
          {canCreate && (
            <Button
              variant="primary"
              size="small"
              icon={<Add20Regular />}
              disabled={loading}
              onClick={onCreateCounterparty}
            >
              Add Counterparty
            </Button>
          )}
        </CommandBar>
      </form>

      {loading ? (
        <div
          role="status"
          className="flex items-center justify-center gap-2 py-8 text-sm text-ink-muted"
        >
          <Spinner size="small" aria-hidden="true" />
          <span>Loading counterparties...</span>
        </div>
      ) : pageData.items.length === 0 ? (
        <div className="border-y border-stroke py-10 text-center text-sm text-ink-muted">
          No active counterparties matched your filter.
        </div>
      ) : (
        <>
          <div className="w-full max-w-full overflow-x-auto pb-1">
            <Table
              size="small"
              aria-label="Counterparties reference data"
              className={mergeClasses(tableStyles.table, tableStyles.minW560)}
            >
              <TableHeader>
                <TableRow>
                  <TableHeaderCell className={tableStyles.headerCell}>Code</TableHeaderCell>
                  <TableHeaderCell className={tableStyles.headerCell}>Legal Name</TableHeaderCell>
                  <TableHeaderCell className={tableStyles.headerCell}>Type</TableHeaderCell>
                  <TableHeaderCell
                    className={mergeClasses(tableStyles.headerCell, 'hidden md:table-cell')}
                  >
                    BIC / SWIFT
                  </TableHeaderCell>
                  <TableHeaderCell
                    className={mergeClasses(tableStyles.headerCell, 'hidden sm:table-cell')}
                  >
                    Rating
                  </TableHeaderCell>
                  <TableHeaderCell className={tableStyles.headerCell}>Status</TableHeaderCell>
                  {canUpdate && (
                    <TableHeaderCell
                      className={mergeClasses(tableStyles.headerCell, tableStyles.headerCellRight)}
                    >
                      Actions
                    </TableHeaderCell>
                  )}
                </TableRow>
              </TableHeader>
              <TableBody>
                {pageData.items.map((cpty) => (
                  <TableRow key={cpty.counterpartyId} className="hover:bg-surface-subtle">
                    <TableCell
                      className={mergeClasses(
                        tableStyles.cell,
                        'whitespace-nowrap font-mono text-xs font-semibold text-ink',
                      )}
                    >
                      {cpty.code}
                    </TableCell>
                    <TableCell className={mergeClasses(tableStyles.cell, 'text-sm text-ink-secondary')}>
                      {cpty.legalName}
                    </TableCell>
                    <TableCell className={mergeClasses(tableStyles.cell, 'whitespace-nowrap')}>
                      <Tag size="extra-small" appearance="outline">
                        {cpty.partyType}
                      </Tag>
                    </TableCell>
                    <TableCell
                      className={mergeClasses(
                        tableStyles.cell,
                        'hidden whitespace-nowrap font-mono text-xs text-ink-muted md:table-cell',
                      )}
                    >
                      {cpty.bicCode ?? '—'}
                    </TableCell>
                    <TableCell
                      className={mergeClasses(
                        tableStyles.cell,
                        'hidden whitespace-nowrap font-mono text-xs text-ink-secondary sm:table-cell',
                      )}
                    >
                      {cpty.riskRating ?? '—'}
                    </TableCell>
                    <TableCell className={mergeClasses(tableStyles.cell, 'whitespace-nowrap')}>
                      <StatusBadge tone={cpty.status === 'ACTIVE' ? 'success' : 'neutral'}>
                        {cpty.status}
                      </StatusBadge>
                    </TableCell>
                    {canUpdate && (
                      <TableCell
                        className={mergeClasses(tableStyles.cell, 'whitespace-nowrap text-right')}
                      >
                        <Button
                          variant="secondary"
                          size="small"
                          icon={<Settings20Regular />}
                          onClick={() => onEditCounterparty(cpty)}
                        >
                          Configure
                        </Button>
                      </TableCell>
                    )}
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </div>

          {pageData.totalPages > 1 && (
            <div className="flex items-center justify-between border-t border-stroke pt-3 text-xs text-ink-muted">
              <span className="tabular-nums">
                Page {pageData.page + 1} of {pageData.totalPages}
              </span>
              <div className="flex items-center gap-2">
                <Button
                  variant="secondary"
                  size="small"
                  disabled={pageData.page <= 0 || loading}
                  onClick={() => void onSearch(initialQuery, pageData.page - 1)}
                >
                  Previous
                </Button>
                <Button
                  variant="secondary"
                  size="small"
                  disabled={pageData.page + 1 >= pageData.totalPages || loading}
                  onClick={() => void onSearch(initialQuery, pageData.page + 1)}
                >
                  Next
                </Button>
              </div>
            </div>
          )}
        </>
      )}
    </div>
  );
}
