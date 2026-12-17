import {
  Select as FluentSelect,
  Table,
  TableBody,
  TableCell,
  TableHeader,
  TableHeaderCell,
  TableRow,
  Tag,
  mergeClasses,
} from '@fluentui/react-components';
import { Add20Regular, Settings20Regular } from '@fluentui/react-icons';
import { useMemo, useState } from 'react';
import { Button } from '../../../components/ui/Button';
import { CommandBar } from '../../../components/ui/CommandBar';
import { useFlatTableStyles } from '../../../components/ui/flatTableStyles';
import { StatusBadge } from '../../../components/ui/StatusBadge';
import type { CurrencyItem, HolidayItem } from '../types';

export interface HolidaysTableProps {
  currencies: readonly CurrencyItem[];
  holidays: readonly HolidayItem[];
  canCreate: boolean;
  canUpdate: boolean;
  onCreateCurrency: () => void;
  onEditCurrency: (currency: CurrencyItem) => void;
  onCreateHoliday: () => void;
  onEditHoliday: (holiday: HolidayItem) => void;
}

export function HolidaysTable({
  currencies,
  holidays,
  canCreate,
  canUpdate,
  onCreateCurrency,
  onEditCurrency,
  onCreateHoliday,
  onEditHoliday,
}: HolidaysTableProps) {
  const tableStyles = useFlatTableStyles();
  const [currencyFilter, setCurrencyFilter] = useState<string>('ALL');

  const filteredHolidays = useMemo(() => {
    if (currencyFilter === 'ALL') {
      return holidays;
    }
    return holidays.filter((item) => item.currencyCode === currencyFilter);
  }, [holidays, currencyFilter]);

  return (
    <div className="space-y-4">
      <section className="space-y-2">
        <div className="flex flex-wrap items-center justify-between gap-2 border-b border-stroke pb-1.5">
          <h2 className="text-sm font-semibold text-ink">
            ISO 4217 Currencies ({currencies.length})
          </h2>
          {canCreate && (
            <Button
              variant="primary"
              size="small"
              icon={<Add20Regular />}
              onClick={onCreateCurrency}
            >
              Add Currency
            </Button>
          )}
        </div>
        <div className="w-full max-w-full overflow-x-auto pb-1">
          <Table
            size="small"
            aria-label="Currencies reference data"
            className={mergeClasses(tableStyles.table, tableStyles.minW520)}
          >
            <TableHeader>
              <TableRow>
                <TableHeaderCell className={tableStyles.headerCell}>Code</TableHeaderCell>
                <TableHeaderCell className={tableStyles.headerCell}>Currency Name</TableHeaderCell>
                <TableHeaderCell className={tableStyles.headerCell}>Calendar</TableHeaderCell>
                <TableHeaderCell
                  className={mergeClasses(tableStyles.headerCell, tableStyles.headerCellRight)}
                >
                  Decimal Scale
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
              {currencies.map((ccy) => (
                <TableRow key={ccy.code} className="hover:bg-surface-subtle">
                  <TableCell
                    className={mergeClasses(
                      tableStyles.cell,
                      'whitespace-nowrap font-mono text-xs font-semibold text-ink',
                    )}
                  >
                    {ccy.code}
                  </TableCell>
                  <TableCell className={mergeClasses(tableStyles.cell, 'text-sm text-ink-secondary')}>
                    {ccy.name}
                  </TableCell>
                  <TableCell className={mergeClasses(tableStyles.cell, 'whitespace-nowrap')}>
                    <Tag size="extra-small" appearance="outline">
                      {ccy.defaultCalendarCode}
                    </Tag>
                  </TableCell>
                  <TableCell
                    className={mergeClasses(
                      tableStyles.cell,
                      'whitespace-nowrap text-right font-mono text-xs tabular-nums text-ink',
                    )}
                  >
                    {ccy.decimalScale}
                  </TableCell>
                  <TableCell className={mergeClasses(tableStyles.cell, 'whitespace-nowrap')}>
                    <StatusBadge tone={ccy.status === 'ACTIVE' ? 'success' : 'neutral'}>
                      {ccy.status}
                    </StatusBadge>
                  </TableCell>
                  {canUpdate && (
                    <TableCell className={mergeClasses(tableStyles.cell, 'whitespace-nowrap text-right')}>
                      <Button
                        variant="secondary"
                        size="small"
                        icon={<Settings20Regular />}
                        onClick={() => onEditCurrency(ccy)}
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
      </section>

      <section className="space-y-2">
        <CommandBar>
          <label htmlFor="holiday-ccy-filter" className="text-xs font-medium text-ink-muted">
            Holiday Currency:
          </label>
          <FluentSelect
            id="holiday-ccy-filter"
            size="small"
            value={currencyFilter}
            onChange={(_ev, data) => setCurrencyFilter(data.value)}
          >
            <option value="ALL">All Currencies</option>
            {currencies.map((ccy) => (
              <option key={ccy.code} value={ccy.code}>
                {ccy.code} ({ccy.defaultCalendarCode})
              </option>
            ))}
          </FluentSelect>
          <span className="ml-auto text-xs tabular-nums text-ink-muted">
            {filteredHolidays.length} scheduled holidays
          </span>
          {canCreate && (
            <Button
              variant="primary"
              size="small"
              icon={<Add20Regular />}
              onClick={onCreateHoliday}
            >
              Add Holiday
            </Button>
          )}
        </CommandBar>

        {filteredHolidays.length === 0 ? (
          <div className="border-y border-stroke py-8 text-center text-sm text-ink-muted">
            No holiday calendar entries found for the selected currency.
          </div>
        ) : (
          <div className="w-full max-w-full overflow-x-auto pb-1">
            <Table
              size="small"
              aria-label="Settlement holiday calendars"
              className={mergeClasses(tableStyles.table, tableStyles.minW520)}
            >
              <TableHeader>
                <TableRow>
                  <TableHeaderCell className={tableStyles.headerCell}>Date</TableHeaderCell>
                  <TableHeaderCell className={tableStyles.headerCell}>Currency</TableHeaderCell>
                  <TableHeaderCell className={tableStyles.headerCell}>Calendar</TableHeaderCell>
                  <TableHeaderCell className={tableStyles.headerCell}>Holiday Name</TableHeaderCell>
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
                {filteredHolidays.map((holiday) => (
                  <TableRow key={holiday.holidayId} className="hover:bg-surface-subtle">
                    <TableCell
                      className={mergeClasses(
                        tableStyles.cell,
                        'whitespace-nowrap font-mono text-xs font-semibold tabular-nums text-ink',
                      )}
                    >
                      {holiday.holidayDate}
                    </TableCell>
                    <TableCell
                      className={mergeClasses(
                        tableStyles.cell,
                        'whitespace-nowrap font-mono text-xs text-ink-secondary',
                      )}
                    >
                      {holiday.currencyCode}
                    </TableCell>
                    <TableCell className={mergeClasses(tableStyles.cell, 'whitespace-nowrap')}>
                      <Tag size="extra-small" appearance="outline">
                        {holiday.calendarCode}
                      </Tag>
                    </TableCell>
                    <TableCell className={mergeClasses(tableStyles.cell, 'text-sm text-ink-secondary')}>
                      {holiday.holidayName}
                    </TableCell>
                    <TableCell className={mergeClasses(tableStyles.cell, 'whitespace-nowrap')}>
                      <StatusBadge tone={holiday.status === 'ACTIVE' ? 'success' : 'neutral'}>
                        {holiday.status}
                      </StatusBadge>
                    </TableCell>
                    {canUpdate && (
                      <TableCell className={mergeClasses(tableStyles.cell, 'whitespace-nowrap text-right')}>
                        <Button
                          variant="secondary"
                          size="small"
                          icon={<Settings20Regular />}
                          onClick={() => onEditHoliday(holiday)}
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
      </section>
    </div>
  );
}
