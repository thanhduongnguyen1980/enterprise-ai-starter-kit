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
import { createCurrencyPair, updateCurrencyPair } from '../api/referenceDataApi';
import type { CurrencyItem, CurrencyPairItem } from '../types';

const RATE_REGEX = /^[0-9]{1,13}(\.[0-9]{1,6})?$/;

export interface CurrencyPairConfigModalProps {
  pair: CurrencyPairItem | null;
  currencies: readonly CurrencyItem[];
  onSaved: (saved: CurrencyPairItem) => void;
  onClose: () => void;
}

export function CurrencyPairConfigModal({
  pair,
  currencies,
  onSaved,
  onClose,
}: CurrencyPairConfigModalProps) {
  const isEdit = pair !== null;
  const activeCurrencies = currencies.filter((c) => c.status === 'ACTIVE');

  const [baseCurrency, setBaseCurrency] = useState(
    pair?.baseCurrency ?? activeCurrencies[0]?.code ?? 'USD',
  );
  const [quoteCurrency, setQuoteCurrency] = useState(
    pair?.quoteCurrency ?? activeCurrencies[1]?.code ?? 'VND',
  );
  const [spotLagDays, setSpotLagDays] = useState(String(pair?.spotLagDays ?? 2));
  const [rateScale, setRateScale] = useState(String(pair?.rateScale ?? 6));
  const [marketReferenceRate, setMarketReferenceRate] = useState(pair?.marketReferenceRate ?? '');
  const [maxToleranceBps, setMaxToleranceBps] = useState(String(pair?.maxToleranceBps ?? 200));
  const [status, setStatus] = useState<'ACTIVE' | 'INACTIVE'>(pair?.status ?? 'ACTIVE');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<ProblemDetailPayload | null>(null);

  const fieldErrors = error ? mapFieldErrors(error.errors) : {};

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setError(null);

    const instancePath = isEdit
      ? `/api/v1/reference-data/currency-pairs/${pair.pairId}`
      : '/api/v1/reference-data/currency-pairs';

    if (!isEdit && baseCurrency === quoteCurrency) {
      setError(
        createClientValidationProblem(
          'Base currency and quote currency must be distinct.',
          instancePath,
          [{ field: 'quoteCurrency', message: 'Select a different quote currency.' }],
        ),
      );
      return;
    }

    const lagRaw = spotLagDays.trim();
    const lag = lagRaw === '' ? Number.NaN : Number(lagRaw);
    if (!Number.isInteger(lag) || lag < 0 || lag > 5) {
      setError(
        createClientValidationProblem('Invalid spot lag days.', instancePath, [
          { field: 'spotLagDays', message: 'Spot lag must be an integer between 0 and 5.' },
        ]),
      );
      return;
    }

    const scaleRaw = rateScale.trim();
    const scale = scaleRaw === '' ? Number.NaN : Number(scaleRaw);
    if (!Number.isInteger(scale) || scale < 0 || scale > 6) {
      setError(
        createClientValidationProblem('Invalid rate scale.', instancePath, [
          { field: 'rateScale', message: 'Rate scale must be an integer between 0 and 6.' },
        ]),
      );
      return;
    }

    const trimmedRate = marketReferenceRate.trim();
    const isPositiveRate = RATE_REGEX.test(trimmedRate) && /[1-9]/.test(trimmedRate);
    if (trimmedRate.length > 0 && !isPositiveRate) {
      setError(
        createClientValidationProblem('Invalid market reference rate.', instancePath, [
          {
            field: 'marketReferenceRate',
            message: 'Enter a positive decimal (max 13 integer digits, 6 decimals) or leave blank.',
          },
        ]),
      );
      return;
    }

    const toleranceRaw = maxToleranceBps.trim();
    const tolerance = toleranceRaw === '' ? Number.NaN : Number(toleranceRaw);
    if (!Number.isInteger(tolerance) || tolerance < 1 || tolerance > 10000) {
      setError(
        createClientValidationProblem('Invalid tolerance (bps).', instancePath, [
          { field: 'maxToleranceBps', message: 'Tolerance must be between 1 and 10000 bps.' },
        ]),
      );
      return;
    }

    setSubmitting(true);
    try {
      const saved = isEdit
        ? await updateCurrencyPair(pair.pairId, {
            spotLagDays: lag,
            rateScale: scale,
            marketReferenceRate: trimmedRate.length > 0 ? trimmedRate : null,
            maxToleranceBps: tolerance,
            status,
            expectedVersion: pair.version,
          })
        : await createCurrencyPair({
            baseCurrency,
            quoteCurrency,
            spotLagDays: lag,
            rateScale: scale,
            marketReferenceRate: trimmedRate.length > 0 ? trimmedRate : null,
            maxToleranceBps: tolerance,
            status,
          });
      onSaved(saved);
    } catch (err) {
      setError(
        toProblemDetail(
          err,
          isEdit ? 'Currency Pair Update Failed' : 'Currency Pair Creation Failed',
          'Could not save currency pair configuration.',
          instancePath,
        ),
      );
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal
      titleId="currency-pair-config-title"
      title={isEdit ? `Configure Currency Pair — ${pair.symbol}` : 'Add Currency Pair'}
      badges={
        isEdit ? (
          <Tag size="extra-small" appearance="outline">
            v{pair.version}
          </Tag>
        ) : undefined
      }
      subtitle={
        <p className="text-xs text-ink-muted">
          Configure FX spot convention, market reference rate, and tolerance bounds.
        </p>
      }
      closeDisabled={submitting}
      onClose={onClose}
    >
      <form onSubmit={(e) => void handleSubmit(e)} className="space-y-4 pt-2">
        <StatusBanner tone="info">
          Changes to currency pair tolerance or status take effect immediately for new FX Spot
          deals and are recorded in the immutable audit trail.
        </StatusBanner>

        {error && <ErrorBanner problem={error} />}

        {!isEdit && (
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <Field label="Base Currency" required validationMessage={fieldErrors.baseCurrency}>
              <Select
                size="small"
                value={baseCurrency}
                disabled={submitting}
                onChange={(_ev, data) => setBaseCurrency(data.value)}
              >
                {activeCurrencies.map((c) => (
                  <option key={c.code} value={c.code}>
                    {c.code} — {c.name}
                  </option>
                ))}
              </Select>
            </Field>

            <Field label="Quote Currency" required validationMessage={fieldErrors.quoteCurrency}>
              <Select
                size="small"
                value={quoteCurrency}
                disabled={submitting}
                onChange={(_ev, data) => setQuoteCurrency(data.value)}
              >
                {activeCurrencies.map((c) => (
                  <option key={c.code} value={c.code}>
                    {c.code} — {c.name}
                  </option>
                ))}
              </Select>
            </Field>
          </div>
        )}

        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <Input
            id="pair-spot-lag"
            label="Spot Lag (Business Days, 0–5)"
            type="number"
            min={0}
            max={5}
            value={spotLagDays}
            disabled={submitting}
            error={fieldErrors.spotLagDays}
            onChange={(e) => setSpotLagDays(e.target.value)}
          />
          <Input
            id="pair-rate-scale"
            label="Rate Scale (0–6)"
            type="number"
            min={0}
            max={6}
            value={rateScale}
            disabled={submitting}
            error={fieldErrors.rateScale}
            onChange={(e) => setRateScale(e.target.value)}
          />
        </div>

        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <Input
            id="pair-market-ref-rate"
            label="Market Reference Rate"
            placeholder="e.g. 25400.000000"
            value={marketReferenceRate}
            disabled={submitting}
            error={fieldErrors.marketReferenceRate}
            onChange={(e) => setMarketReferenceRate(e.target.value)}
          />
          <Input
            id="pair-tolerance-bps"
            label="Max Tolerance (bps, 1–10000)"
            type="number"
            min={1}
            max={10000}
            value={maxToleranceBps}
            disabled={submitting}
            error={fieldErrors.maxToleranceBps}
            onChange={(e) => setMaxToleranceBps(e.target.value)}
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
            {submitting ? 'Saving...' : isEdit ? 'Save Currency Pair' : 'Create Currency Pair'}
          </Button>
        </div>
      </form>
    </Modal>
  );
}
