import { Select as FluentSelect, Tag } from '@fluentui/react-components';
import { useState, type FormEvent } from 'react';
import { Button } from '../../../components/ui/Button';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
import { Input } from '../../../components/ui/Input';
import { Modal } from '../../../components/ui/Modal';
import {
  createClientValidationProblem,
  mapFieldErrors,
  toProblemDetail,
  type ProblemDetailPayload,
} from '../../../lib/problemDetailMapper';
import type { CounterpartyItem } from '../../referencedata/types';
import { createCounterpartyLimit, updateCounterpartyLimit } from '../api/limitsApi';
import { LIMIT_TIER_LABELS, type CounterpartyLimitItem, type LimitStatus } from '../types';

const POSITIVE_AMOUNT_REGEX = /^[0-9]{1,15}(\.[0-9]{1,4})?$/;
const WARNING_PCT_REGEX = /^(?:[5-8][0-9]|9[0-9])(?:\.[0-9]{1,2})?$/;

export interface LimitConfigModalProps {
  existingLimit: CounterpartyLimitItem | null;
  counterparties: CounterpartyItem[];
  onSaved: (saved: CounterpartyLimitItem) => void;
  onClose: () => void;
}

export function LimitConfigModal({
  existingLimit,
  counterparties,
  onSaved,
  onClose,
}: LimitConfigModalProps) {
  const isEdit = existingLimit !== null;
  const [counterpartyId, setCounterpartyId] = useState(
    existingLimit?.counterpartyId ?? counterparties[0]?.counterpartyId ?? '',
  );
  const [tier, setTier] = useState(String(existingLimit?.tier ?? 4));
  const [limitAmountVnd, setLimitAmountVnd] = useState(existingLimit?.limitAmountVnd ?? '');
  const [warningThresholdPct, setWarningThresholdPct] = useState(
    existingLimit?.warningThresholdPct ?? '80.00',
  );
  const [status, setStatus] = useState<LimitStatus>(existingLimit?.status ?? 'ACTIVE');
  const [reason, setReason] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<ProblemDetailPayload | null>(null);

  const fieldErrors = error ? mapFieldErrors(error.errors) : {};

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setError(null);

    const trimmedAmount = limitAmountVnd.trim();
    const trimmedPct = warningThresholdPct.trim();
    const trimmedReason = reason.trim();
    const instancePath = isEdit ? `/api/v1/limits/${existingLimit.limitId}` : '/api/v1/limits';
    const errors: Array<{ field: string; message: string }> = [];

    if (!isEdit && !counterpartyId) {
      errors.push({ field: 'counterpartyId', message: 'Select an active counterparty.' });
    }
    if (!POSITIVE_AMOUNT_REGEX.test(trimmedAmount) || !/[1-9]/.test(trimmedAmount)) {
      errors.push({
        field: 'limitAmountVnd',
        message: 'Enter a positive VND decimal string (max 15 integer digits, 4 decimals).',
      });
    }
    if (!WARNING_PCT_REGEX.test(trimmedPct)) {
      errors.push({
        field: 'warningThresholdPct',
        message: 'Enter a warning percentage between 50.00 and 99.00.',
      });
    }
    if (trimmedReason.length < 3 || trimmedReason.length > 500) {
      errors.push({ field: 'reason', message: 'Reason must be between 3 and 500 characters.' });
    }

    if (errors.length > 0) {
      setError(createClientValidationProblem('Please fix the highlighted limit fields.', instancePath, errors));
      return;
    }

    setSubmitting(true);
    try {
      const saved = isEdit
        ? await updateCounterpartyLimit(existingLimit.limitId, {
            limitAmountVnd: trimmedAmount,
            warningThresholdPct: trimmedPct,
            status,
            expectedVersion: existingLimit.version,
            reason: trimmedReason,
          })
        : await createCounterpartyLimit({
            counterpartyId,
            tier: Number(tier),
            limitCurrency: 'VND',
            limitAmountVnd: trimmedAmount,
            warningThresholdPct: trimmedPct,
            status,
            reason: trimmedReason,
          });
      onSaved(saved);
    } catch (err) {
      setError(
        toProblemDetail(
          err,
          isEdit ? 'Limit Update Failed' : 'Limit Creation Failed',
          'Could not save counterparty credit limit.',
          instancePath,
        ),
      );
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal
      titleId="limit-config-modal-title"
      title={
        isEdit
          ? `Edit Credit Limit — ${existingLimit.counterpartyCode ?? existingLimit.counterpartyId}`
          : 'Create Counterparty Credit Limit'
      }
      badges={
        isEdit ? (
          <>
            <Tag size="extra-small" appearance="outline">
              Tier {existingLimit.tier} ({LIMIT_TIER_LABELS[existingLimit.tier] ?? 'Custom'})
            </Tag>
            <Tag size="extra-small" appearance="outline">
              v{existingLimit.version}
            </Tag>
          </>
        ) : (
          <Tag size="extra-small" appearance="outline">
            VND Base
          </Tag>
        )
      }
      closeDisabled={submitting}
      onClose={onClose}
    >
      <form id="limit-config-form" onSubmit={handleSubmit} className="space-y-4">
        {error && <ErrorBanner problem={error} />}

        <div className="grid grid-cols-1 gap-x-6 gap-y-4 md:grid-cols-2">
          {!isEdit && (
            <>
              <div>
                <label htmlFor="limit-counterparty" className="mb-1 block text-xs font-medium text-ink-secondary">
                  Counterparty
                </label>
                <FluentSelect
                  id="limit-counterparty"
                  className="w-full"
                  value={counterpartyId}
                  disabled={submitting || counterparties.length === 0}
                  onChange={(_ev, data) => setCounterpartyId(data.value)}
                >
                  {counterparties.length === 0 ? (
                    <option value="">No active counterparties loaded</option>
                  ) : (
                    counterparties.map((cpty) => (
                      <option key={cpty.counterpartyId} value={cpty.counterpartyId}>
                        {cpty.code} — {cpty.legalName}
                      </option>
                    ))
                  )}
                </FluentSelect>
                {fieldErrors.counterpartyId && (
                  <p className="mt-1 text-xs text-status-danger-fg" role="alert">
                    {fieldErrors.counterpartyId}
                  </p>
                )}
              </div>

              <div>
                <label htmlFor="limit-tier" className="mb-1 block text-xs font-medium text-ink-secondary">
                  Limit Tier
                </label>
                <FluentSelect
                  id="limit-tier"
                  className="w-full"
                  value={tier}
                  disabled={submitting}
                  onChange={(_ev, data) => setTier(data.value)}
                >
                  {[1, 2, 3, 4, 5].map((value) => (
                    <option key={value} value={String(value)}>
                      Tier {value} — {LIMIT_TIER_LABELS[value]}
                    </option>
                  ))}
                </FluentSelect>
                {fieldErrors.tier && (
                  <p className="mt-1 text-xs text-status-danger-fg" role="alert">
                    {fieldErrors.tier}
                  </p>
                )}
              </div>
            </>
          )}

          <Input
            id="limit-amount-vnd"
            label="Limit Amount (VND)"
            placeholder="50000000000.0000"
            value={limitAmountVnd}
            error={fieldErrors.limitAmountVnd}
            disabled={submitting}
            onChange={(event) => setLimitAmountVnd(event.target.value)}
          />

          <Input
            id="limit-warning-pct"
            label="Warning Threshold (%)"
            placeholder="80.00"
            value={warningThresholdPct}
            error={fieldErrors.warningThresholdPct}
            disabled={submitting}
            onChange={(event) => setWarningThresholdPct(event.target.value)}
          />

          <div>
            <label htmlFor="limit-status" className="mb-1 block text-xs font-medium text-ink-secondary">
              Status
            </label>
            <FluentSelect
              id="limit-status"
              className="w-full"
              value={status}
              disabled={submitting}
              onChange={(_ev, data) => {
                const next = data.value === 'INACTIVE' ? 'INACTIVE' : 'ACTIVE';
                setStatus(next);
              }}
            >
              <option value="ACTIVE">ACTIVE</option>
              <option value="INACTIVE">INACTIVE</option>
            </FluentSelect>
          </div>

          <Input
            id="limit-reason"
            label="Audit Reason"
            placeholder="e.g. Annual credit committee approval"
            maxLength={500}
            value={reason}
            error={fieldErrors.reason}
            disabled={submitting}
            onChange={(event) => setReason(event.target.value)}
          />
        </div>

        <div className="flex justify-end gap-2 border-t border-stroke pt-4">
          <Button variant="secondary" disabled={submitting} onClick={onClose}>
            Cancel
          </Button>
          <Button
            type="submit"
            variant="primary"
            disabled={submitting || (!isEdit && counterparties.length === 0)}
          >
            {submitting ? 'Saving...' : isEdit ? 'Save Limit' : 'Create Limit'}
          </Button>
        </div>
      </form>
    </Modal>
  );
}
