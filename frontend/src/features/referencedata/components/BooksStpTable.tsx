import {
  Table,
  TableBody,
  TableCell,
  TableHeader,
  TableHeaderCell,
  TableRow,
  Tag,
  mergeClasses,
} from '@fluentui/react-components';
import { Settings20Regular } from '@fluentui/react-icons';
import { Button } from '../../../components/ui/Button';
import { useFlatTableStyles } from '../../../components/ui/flatTableStyles';
import { StatusBadge } from '../../../components/ui/StatusBadge';
import { formatMoneyString } from '../../../lib/formatMoney';
import type { BookItem } from '../types';

export interface BooksStpTableProps {
  books: readonly BookItem[];
  canUpdateStp: boolean;
  onConfigureStp: (book: BookItem) => void;
}

export function BooksStpTable({ books, canUpdateStp, onConfigureStp }: BooksStpTableProps) {
  const tableStyles = useFlatTableStyles();

  if (books.length === 0) {
    return (
      <div className="border-y border-stroke py-10 text-center text-sm text-ink-muted">
        No active trading books available for your assigned desk scope.
      </div>
    );
  }

  return (
    <div className="w-full max-w-full overflow-x-auto pb-1">
      <Table
        size="small"
        aria-label="Trading books and STP configuration"
        className={mergeClasses(tableStyles.table, tableStyles.minW640)}
      >
        <TableHeader>
          <TableRow>
            <TableHeaderCell className={tableStyles.headerCell}>Book Code</TableHeaderCell>
            <TableHeaderCell className={tableStyles.headerCell}>Name</TableHeaderCell>
            <TableHeaderCell className={tableStyles.headerCell}>Desk</TableHeaderCell>
            <TableHeaderCell className={mergeClasses(tableStyles.headerCell, 'hidden md:table-cell')}>
              Base Ccy
            </TableHeaderCell>
            <TableHeaderCell className={tableStyles.headerCell}>STP Policy</TableHeaderCell>
            <TableHeaderCell
              className={mergeClasses(tableStyles.headerCell, tableStyles.headerCellRight)}
            >
              STP Max (VND)
            </TableHeaderCell>
            <TableHeaderCell className={mergeClasses(tableStyles.headerCell, 'hidden sm:table-cell')}>
              Status
            </TableHeaderCell>
            {canUpdateStp && (
              <TableHeaderCell
                className={mergeClasses(tableStyles.headerCell, tableStyles.headerCellRight)}
              >
                Actions
              </TableHeaderCell>
            )}
          </TableRow>
        </TableHeader>
        <TableBody>
          {books.map((book) => (
            <TableRow key={book.bookId} className="hover:bg-surface-subtle">
              <TableCell
                className={mergeClasses(
                  tableStyles.cell,
                  'whitespace-nowrap font-mono text-xs font-semibold text-ink',
                )}
              >
                {book.code}
              </TableCell>
              <TableCell className={mergeClasses(tableStyles.cell, 'text-sm text-ink-secondary')}>
                {book.name}
              </TableCell>
              <TableCell className={mergeClasses(tableStyles.cell, 'whitespace-nowrap')}>
                <Tag size="extra-small" appearance="outline">
                  {book.deskCode}
                </Tag>
              </TableCell>
              <TableCell
                className={mergeClasses(
                  tableStyles.cell,
                  'hidden whitespace-nowrap font-mono text-xs text-ink-muted md:table-cell',
                )}
              >
                {book.baseCurrency}
              </TableCell>
              <TableCell className={mergeClasses(tableStyles.cell, 'whitespace-nowrap')}>
                {book.stpEnabled ? (
                  <StatusBadge tone="warning">STP Enabled</StatusBadge>
                ) : (
                  <StatusBadge tone="neutral">4-Eyes Only</StatusBadge>
                )}
              </TableCell>
              <TableCell
                className={mergeClasses(
                  tableStyles.cell,
                  'whitespace-nowrap text-right font-mono text-xs tabular-nums text-ink',
                )}
              >
                {book.stpMaxAmountVnd ? formatMoneyString(book.stpMaxAmountVnd, 'VND') : '—'}
              </TableCell>
              <TableCell
                className={mergeClasses(tableStyles.cell, 'hidden whitespace-nowrap sm:table-cell')}
              >
                <StatusBadge tone={book.status === 'ACTIVE' ? 'success' : 'neutral'}>
                  {book.status}
                </StatusBadge>
              </TableCell>
              {canUpdateStp && (
                <TableCell className={mergeClasses(tableStyles.cell, 'whitespace-nowrap text-right')}>
                  <Button
                    variant="secondary"
                    size="small"
                    icon={<Settings20Regular />}
                    onClick={() => onConfigureStp(book)}
                  >
                    Configure STP
                  </Button>
                </TableCell>
              )}
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </div>
  );
}
