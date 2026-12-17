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
import { useMemo, useState } from 'react';
import { CommandBar } from '../../../components/ui/CommandBar';
import { useFlatTableStyles } from '../../../components/ui/flatTableStyles';
import type { CurrencyItem, HolidayItem } from '../types';

export interface HolidaysTableProps {
  currencies: readonly CurrencyItem[];
  holidays: readonly HolidayItem[];
}

export function HolidaysTable({ currencies, holidays }: HolidaysTableProps) {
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
        <h2 className="border-b border-stroke pb-1.5 text-sm font-semibold text-ink">
          ISO 4217 Currencies ({currencies.length})
        </h2>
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
