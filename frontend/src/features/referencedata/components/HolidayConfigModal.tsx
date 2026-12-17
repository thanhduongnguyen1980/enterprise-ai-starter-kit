import { Field, Select, Tag } from '@fluentui/react-components';
import { useState, type FormEvent } from 'react';
import { Button } from '../../../components/ui/Button';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
import { Input } from '../../../components/ui/Input';
import { Modal } from '../../../components/ui/Modal';
import { StatusBanner } from '../../../components/ui/StatusBanner';
import {
  createClientValidationProblem,
  mapFieldErrors,
  toProblemDetail,
  type ProblemDetailPayload,
} from '../../../lib/problemDetailMapper';
import { createHoliday, updateHoliday } from '../api/referenceDataApi';
import type { CurrencyItem, HolidayItem } from '../types';

export interface HolidayConfigModalProps {
  holiday: HolidayItem | null;
  currencies: readonly CurrencyItem[];
  onSaved: (saved: HolidayItem) => void;
  onClose: () => void;
}

export function HolidayConfigModal({
  holiday,
  currencies,
  onSaved,
  onClose,
}: HolidayConfigModalProps) {
  const isEdit = holiday !== null;
  const activeCurrencies = currencies.filter((c) => c.status === 'ACTIVE');
  const initialCurrency = holiday?.currencyCode ?? activeCurrencies[0]?.code ?? 'VND';
  const initialCalendar =
    holiday?.calendarCode ??
    currencies.find((c) => c.code === initialCurrency)?.defaultCalendarCode ??
    'VN';

  const [currencyCode, setCurrencyCode] = useState(initialCurrency);
  const [calendarCode, setCalendarCode] = useState(initialCalendar);
  const [holidayDate, setHolidayDate] = useState(holiday?.holidayDate ?? '');
  const [holidayName, setHolidayName] = useState(holiday?.holidayName ?? '');
  const [status, setStatus] = useState<'ACTIVE' | 'INACTIVE'>(holiday?.status ?? 'ACTIVE');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<ProblemDetailPayload | null>(null);

  const fieldErrors = error ? mapFieldErrors(error.errors) : {};

  function handleCurrencyChange(nextCode: string) {
    setCurrencyCode(nextCode);
    const matched = currencies.find((c) => c.code === nextCode);
    if (matched) {
      setCalendarCode(matched.defaultCalendarCode);
    }
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setError(null);

    const instancePath = isEdit
      ? `/api/v1/reference-data/holidays/${holiday.holidayId}`
      : '/api/v1/reference-data/holidays';

    if (!/^\d{4}-\d{2}-\d{2}$/.test(holidayDate.trim())) {
      setError(
        createClientValidationProblem('Invalid holiday date.', instancePath, [
          { field: 'holidayDate', message: 'Enter a valid date (YYYY-MM-DD).' },
        ]),
      );
      return;
    }

    if (holidayName.trim().length < 2) {
      setError(
        createClientValidationProblem('Invalid holiday name.', instancePath, [
          { field: 'holidayName', message: 'Holiday name must be at least 2 characters.' },
        ]),
      );
      return;
    }

    setSubmitting(true);
    try {
      const saved = isEdit
        ? await updateHoliday(holiday.holidayId, {
            calendarCode: calendarCode.trim().toUpperCase(),
            holidayDate: holidayDate.trim(),
            holidayName: holidayName.trim(),
            status,
            expectedVersion: holiday.version,
          })
        : await createHoliday({
            currencyCode,
            calendarCode: calendarCode.trim().toUpperCase(),
            holidayDate: holidayDate.trim(),
            holidayName: holidayName.trim(),
            status,
          });
      onSaved(saved);
    } catch (err) {
      setError(
        toProblemDetail(
          err,
          isEdit ? 'Holiday Update Failed' : 'Holiday Creation Failed',
          'Could not save holiday entry.',
          instancePath,
        ),
      );
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal
      titleId="holiday-config-title"
      title={isEdit ? `Configure Holiday — ${holiday.currencyCode} (${holiday.holidayDate})` : 'Add Holiday'}
      badges={
        isEdit ? (
          <Tag size="extra-small" appearance="outline">
            v{holiday.version}
          </Tag>
        ) : undefined
      }
      subtitle={
        <p className="text-xs text-ink-muted">
          Settlement holiday calendar entry used by BusinessDayCalculator for FX Spot value dates.
        </p>
      }
      closeDisabled={submitting}
      onClose={onClose}
    >
      <form onSubmit={(e) => void handleSubmit(e)} className="space-y-4 pt-2">
        <StatusBanner tone="info">
          Deactivating a holiday sets its status to INACTIVE without deleting historical records.
        </StatusBanner>

        {error && <ErrorBanner problem={error} />}

        {!isEdit && (
          <Field label="Currency" required validationMessage={fieldErrors.currencyCode}>
            <Select
              size="small"
              value={currencyCode}
              disabled={submitting}
              onChange={(_ev, data) => handleCurrencyChange(data.value)}
            >
              {activeCurrencies.map((c) => (
                <option key={c.code} value={c.code}>
                  {c.code} — {c.name}
                </option>
              ))}
            </Select>
          </Field>
        )}

        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <Input
            id="holiday-date"
            label="Holiday Date"
            type="date"
            value={holidayDate}
            disabled={submitting}
            error={fieldErrors.holidayDate}
            onChange={(e) => setHolidayDate(e.target.value)}
          />
          <Input
            id="holiday-calendar"
            label="Calendar Code"
            placeholder="e.g. VN"
            value={calendarCode}
            disabled={submitting}
            error={fieldErrors.calendarCode}
            onChange={(e) => setCalendarCode(e.target.value)}
          />
        </div>

        <Input
          id="holiday-name"
          label="Holiday Name"
          placeholder="e.g. Hung Kings Commemoration Day"
          value={holidayName}
          disabled={submitting}
          error={fieldErrors.holidayName}
          onChange={(e) => setHolidayName(e.target.value)}
        />

        <Field label="Status" validationMessage={fieldErrors.status}>
          <Select
            size="small"
            value={status}
            disabled={submitting}
            onChange={(_ev, data) => setStatus(data.value as 'ACTIVE' | 'INACTIVE')}
          >
            <option value="ACTIVE">ACTIVE</option>
            <option value="INACTIVE">INACTIVE</option>
          </Select>
        </Field>

        <div className="flex justify-end gap-2 border-t border-stroke pt-3">
          <Button variant="secondary" size="small" disabled={submitting} onClick={onClose}>
            Cancel
          </Button>
          <Button type="submit" variant="primary" size="small" disabled={submitting}>
            {submitting ? 'Saving...' : isEdit ? 'Save Holiday' : 'Create Holiday'}
          </Button>
        </div>
      </form>
    </Modal>
  );
}
