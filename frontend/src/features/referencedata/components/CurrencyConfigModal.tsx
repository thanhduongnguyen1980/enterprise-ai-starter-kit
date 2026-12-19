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
import { createCurrency, updateCurrency } from '../api/referenceDataApi';
import type { CurrencyItem } from '../types';

const ISO_CCY_REGEX = /^[A-Z]{3}$/;

export interface CurrencyConfigModalProps {
  currency: CurrencyItem | null;
  onSaved: (saved: CurrencyItem) => void;
  onClose: () => void;
}

export function CurrencyConfigModal({ currency, onSaved, onClose }: CurrencyConfigModalProps) {
  const isEdit = currency !== null;

  const [code, setCode] = useState(currency?.code ?? '');
  const [name, setName] = useState(currency?.name ?? '');
  const [decimalScale, setDecimalScale] = useState(String(currency?.decimalScale ?? 2));
  const [defaultCalendarCode, setDefaultCalendarCode] = useState(
    currency?.defaultCalendarCode ?? '',
  );
  const [status, setStatus] = useState<'ACTIVE' | 'INACTIVE'>(currency?.status ?? 'ACTIVE');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<ProblemDetailPayload | null>(null);

  const fieldErrors = error ? mapFieldErrors(error.errors) : {};

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setError(null);

    const normalizedCode = code.trim().toUpperCase();
    const instancePath = isEdit
      ? `/api/v1/reference-data/currencies/${normalizedCode}`
      : '/api/v1/reference-data/currencies';

    if (!isEdit && !ISO_CCY_REGEX.test(normalizedCode)) {
      setError(
        createClientValidationProblem('Invalid ISO 4217 currency code.', instancePath, [
          { field: 'code', message: 'Use a 3-letter uppercase ISO 4217 code (e.g. GBP).' },
        ]),
      );
      return;
    }

    const scaleRaw = decimalScale.trim();
    const scale = scaleRaw === '' ? Number.NaN : Number(scaleRaw);
    if (!Number.isInteger(scale) || scale < 0 || scale > 4) {
      setError(
        createClientValidationProblem('Invalid decimal scale.', instancePath, [
          { field: 'decimalScale', message: 'Decimal scale must be an integer between 0 and 4.' },
        ]),
      );
      return;
    }

    if (name.trim().length < 2) {
      setError(
        createClientValidationProblem('Invalid currency name.', instancePath, [
          { field: 'name', message: 'Currency name must be at least 2 characters.' },
        ]),
      );
      return;
    }

    if (defaultCalendarCode.trim().length < 2) {
      setError(
        createClientValidationProblem('Invalid calendar code.', instancePath, [
          { field: 'defaultCalendarCode', message: 'Calendar code must be 2..16 characters.' },
        ]),
      );
      return;
    }

    setSubmitting(true);
    try {
      const saved = isEdit
        ? await updateCurrency(currency.code, {
            name: name.trim(),
            decimalScale: scale,
            defaultCalendarCode: defaultCalendarCode.trim().toUpperCase(),
            status,
            expectedVersion: currency.version,
          })
        : await createCurrency({
            code: normalizedCode,
            name: name.trim(),
            decimalScale: scale,
            defaultCalendarCode: defaultCalendarCode.trim().toUpperCase(),
            status,
          });
      onSaved(saved);
    } catch (err) {
      setError(
        toProblemDetail(
          err,
          isEdit ? 'Currency Update Failed' : 'Currency Creation Failed',
          'Could not save currency configuration.',
          instancePath,
        ),
      );
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal
      titleId="currency-config-title"
      title={isEdit ? `Configure Currency — ${currency.code}` : 'Add Currency'}
      badges={
        isEdit ? (
          <Tag size="extra-small" appearance="outline">
            v{currency.version}
          </Tag>
        ) : undefined
      }
      subtitle={
        <p className="text-xs text-ink-muted">
          ISO 4217 currency precision and default settlement holiday calendar.
        </p>
      }
      closeDisabled={submitting}
      onClose={onClose}
    >
      <form onSubmit={(e) => void handleSubmit(e)} className="space-y-4 pt-2">
        <StatusBanner tone="info">
          Currency precision controls rounding on FX Spot legs and contractual cashflows.
        </StatusBanner>

        {error && <ErrorBanner problem={error} />}

        {!isEdit && (
          <Input
            id="ccy-code"
            label="ISO 4217 Code"
            placeholder="e.g. GBP"
            value={code}
            disabled={submitting}
            error={fieldErrors.code}
            onChange={(e) => setCode(e.target.value)}
          />
        )}

        <Input
          id="ccy-name"
          label="Currency Name"
          placeholder="e.g. British Pound"
          value={name}
          disabled={submitting}
          error={fieldErrors.name}
          onChange={(e) => setName(e.target.value)}
        />

        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <Input
            id="ccy-scale"
            label="Decimal Scale (0–4)"
            type="number"
            min={0}
            max={4}
            value={decimalScale}
            disabled={submitting}
            error={fieldErrors.decimalScale}
            onChange={(e) => setDecimalScale(e.target.value)}
          />
          <Input
            id="ccy-calendar"
            label="Default Calendar Code"
            placeholder="e.g. UK"
            value={defaultCalendarCode}
            disabled={submitting}
            error={fieldErrors.defaultCalendarCode}
            onChange={(e) => setDefaultCalendarCode(e.target.value)}
          />
        </div>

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
            {submitting ? 'Saving...' : isEdit ? 'Save Currency' : 'Create Currency'}
          </Button>
        </div>
      </form>
    </Modal>
  );
}
