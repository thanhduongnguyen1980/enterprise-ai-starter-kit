import {
  Table,
  TableBody,
  TableCell,
  TableHeader,
  TableHeaderCell,
  TableRow,
  mergeClasses,
} from '@fluentui/react-components';
import { Add20Regular, Settings20Regular } from '@fluentui/react-icons';
import { Button } from '../../../components/ui/Button';
import { CommandBar } from '../../../components/ui/CommandBar';
import { useFlatTableStyles } from '../../../components/ui/flatTableStyles';
import { StatusBadge } from '../../../components/ui/StatusBadge';
import type { CurrencyPairItem } from '../types';

export interface CurrencyPairsTableProps {
  pairs: readonly CurrencyPairItem[];
  canCreate: boolean;
  canUpdate: boolean;
  onCreatePair: () => void;
  onEditPair: (pair: CurrencyPairItem) => void;
}

export function CurrencyPairsTable({
  pairs,
  canCreate,
  canUpdate,
  onCreatePair,
  onEditPair,
}: CurrencyPairsTableProps) {
  const tableStyles = useFlatTableStyles();

  return (
    <div className="space-y-3">
      <CommandBar>
        <span className="text-xs tabular-nums text-ink-muted">
          {pairs.length} currency pairs configured
        </span>
        {canCreate && (
          <Button
            variant="primary"
            size="small"
            icon={<Add20Regular />}
            className="ml-auto"
            onClick={onCreatePair}
          >
            Add Currency Pair
          </Button>
        )}
      </CommandBar>

      {pairs.length === 0 ? (
        <div className="border-y border-stroke py-10 text-center text-sm text-ink-muted">
          No currency pairs configured.
        </div>
      ) : (
        <div className="w-full max-w-full overflow-x-auto pb-1">
          <Table
            size="small"
            aria-label="Currency pairs reference data"
            className={mergeClasses(tableStyles.table, tableStyles.minW560)}
          >
            <TableHeader>
              <TableRow>
                <TableHeaderCell className={tableStyles.headerCell}>Pair</TableHeaderCell>
                <TableHeaderCell className={tableStyles.headerCell}>Spot Convention</TableHeaderCell>
                <TableHeaderCell
                  className={mergeClasses(tableStyles.headerCell, tableStyles.headerCellRight)}
                >
                  Market Ref Rate
                </TableHeaderCell>
                <TableHeaderCell
                  className={mergeClasses(tableStyles.headerCell, tableStyles.headerCellRight)}
                >
                  Tolerance (bps)
                </TableHeaderCell>
                <TableHeaderCell
                  className={mergeClasses(
                    tableStyles.headerCell,
                    tableStyles.headerCellRight,
                    'hidden sm:table-cell',
                  )}
                >
                  Rate Scale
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
              {pairs.map((pair) => (
                <TableRow key={pair.pairId} className="hover:bg-surface-subtle">
                  <TableCell
                    className={mergeClasses(
                      tableStyles.cell,
                      'whitespace-nowrap font-mono text-xs font-semibold text-ink',
                    )}
                  >
                    {pair.symbol}
                  </TableCell>
                  <TableCell
                    className={mergeClasses(
                      tableStyles.cell,
                      'whitespace-nowrap font-mono text-xs text-ink-secondary',
                    )}
                  >
                    T+{pair.spotLagDays}
                  </TableCell>
                  <TableCell
                    className={mergeClasses(
                      tableStyles.cell,
                      'whitespace-nowrap text-right font-mono text-xs tabular-nums text-ink',
                    )}
                  >
                    {pair.marketReferenceRate ?? '—'}
                  </TableCell>
                  <TableCell
                    className={mergeClasses(
                      tableStyles.cell,
                      'whitespace-nowrap text-right font-mono text-xs tabular-nums text-ink-secondary',
                    )}
                  >
                    ±{pair.maxToleranceBps}
                  </TableCell>
                  <TableCell
                    className={mergeClasses(
                      tableStyles.cell,
                      'hidden whitespace-nowrap text-right font-mono text-xs tabular-nums text-ink-muted sm:table-cell',
                    )}
                  >
                    {pair.rateScale}
                  </TableCell>
                  <TableCell className={mergeClasses(tableStyles.cell, 'whitespace-nowrap')}>
                    <StatusBadge tone={pair.status === 'ACTIVE' ? 'success' : 'neutral'}>
                      {pair.status}
                    </StatusBadge>
                  </TableCell>
                  {canUpdate && (
                    <TableCell className={mergeClasses(tableStyles.cell, 'whitespace-nowrap text-right')}>
                      <Button
                        variant="secondary"
                        size="small"
                        icon={<Settings20Regular />}
                        onClick={() => onEditPair(pair)}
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
      )}
    </div>
  );
}
