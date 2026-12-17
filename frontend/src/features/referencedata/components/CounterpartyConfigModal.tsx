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
import { createCounterparty, updateCounterparty } from '../api/referenceDataApi';
import type { CounterpartyItem } from '../types';

const PARTY_TYPES = ['BANK', 'INTERBANK', 'CORPORATE', 'FI', 'CENTRAL_BANK'] as const;
const CODE_REGEX = /^[A-Z0-9_]{2,32}$/;

export interface CounterpartyConfigModalProps {
  counterparty: CounterpartyItem | null;
  onSaved: (saved: CounterpartyItem) => void;
  onClose: () => void;
}

export function CounterpartyConfigModal({
  counterparty,
  onSaved,
  onClose,
}: CounterpartyConfigModalProps) {
  const isEdit = counterparty !== null;

  const [code, setCode] = useState(counterparty?.code ?? '');
  const [legalName, setLegalName] = useState(counterparty?.legalName ?? '');
  const [bicCode, setBicCode] = useState(counterparty?.bicCode ?? '');
  const [partyType, setPartyType] = useState<
    'BANK' | 'INTERBANK' | 'CORPORATE' | 'FI' | 'CENTRAL_BANK'
  >((counterparty?.partyType as (typeof PARTY_TYPES)[number]) ?? 'BANK');
  const [riskRating, setRiskRating] = useState(counterparty?.riskRating ?? '');
  const [status, setStatus] = useState<'ACTIVE' | 'INACTIVE'>(counterparty?.status ?? 'ACTIVE');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<ProblemDetailPayload | null>(null);

  const fieldErrors = error ? mapFieldErrors(error.errors) : {};

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setError(null);

    const instancePath = isEdit
      ? `/api/v1/reference-data/counterparties/${counterparty.counterpartyId}`
      : '/api/v1/reference-data/counterparties';

    const normalizedCode = code.trim().toUpperCase();
    if (!isEdit && !CODE_REGEX.test(normalizedCode)) {
      setError(
        createClientValidationProblem('Invalid counterparty code.', instancePath, [
          {
            field: 'code',
            message: 'Use 2..32 uppercase letters, digits, or underscores (e.g. CPTY_HSBC).',
          },
        ]),
      );
      return;
    }

    const trimmedName = legalName.trim();
    if (trimmedName.length < 2 || trimmedName.length > 160) {
      setError(
        createClientValidationProblem('Invalid legal name.', instancePath, [
          { field: 'legalName', message: 'Legal name must be 2..160 characters.' },
        ]),
      );
      return;
    }

    setSubmitting(true);
    try {
      const saved = isEdit
        ? await updateCounterparty(counterparty.counterpartyId, {
            legalName: trimmedName,
            bicCode: bicCode.trim().length > 0 ? bicCode.trim().toUpperCase() : null,
            partyType,
            riskRating: riskRating.trim().length > 0 ? riskRating.trim().toUpperCase() : null,
            status,
            expectedVersion: counterparty.version,
          })
        : await createCounterparty({
            code: normalizedCode,
            legalName: trimmedName,
            bicCode: bicCode.trim().length > 0 ? bicCode.trim().toUpperCase() : null,
            partyType,
            riskRating: riskRating.trim().length > 0 ? riskRating.trim().toUpperCase() : null,
            status,
          });
      onSaved(saved);
    } catch (err) {
      setError(
        toProblemDetail(
          err,
          isEdit ? 'Counterparty Update Failed' : 'Counterparty Creation Failed',
          'Could not save counterparty configuration.',
          instancePath,
        ),
      );
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal
      titleId="counterparty-config-title"
      title={isEdit ? `Configure Counterparty — ${counterparty.code}` : 'Add Counterparty'}
      badges={
        isEdit ? (
          <Tag size="extra-small" appearance="outline">
            v{counterparty.version}
          </Tag>
        ) : undefined
      }
      subtitle={
        <p className="text-xs text-ink-muted">
          Maintain counterparty classification, SWIFT BIC, risk rating, and active status.
        </p>
      }
      closeDisabled={submitting}
      onClose={onClose}
    >
      <form onSubmit={(e) => void handleSubmit(e)} className="space-y-4 pt-2">
        <StatusBanner tone="info">
          Counterparties are never hard-deleted; set status to INACTIVE to block new deal capture
          while preserving audit history.
        </StatusBanner>

        {error && <ErrorBanner problem={error} />}

        {!isEdit && (
          <Input
            id="cpty-code"
            label="Counterparty Code"
            placeholder="e.g. CPTY_HSBC_VN"
            value={code}
            disabled={submitting}
            error={fieldErrors.code}
            onChange={(e) => setCode(e.target.value)}
          />
        )}

        <Input
          id="cpty-legal-name"
          label="Legal Name"
          placeholder="e.g. HSBC Bank (Vietnam) Ltd."
          value={legalName}
          disabled={submitting}
          error={fieldErrors.legalName}
          onChange={(e) => setLegalName(e.target.value)}
        />

        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <Field label="Party Type" required validationMessage={fieldErrors.partyType}>
            <Select
              size="small"
              value={partyType}
              disabled={submitting}
              onChange={(_ev, data) =>
                setPartyType(data.value as (typeof PARTY_TYPES)[number])
              }
            >
              {PARTY_TYPES.map((type) => (
                <option key={type} value={type}>
                  {type}
                </option>
              ))}
            </Select>
          </Field>

          <Input
            id="cpty-bic"
            label="SWIFT BIC (Optional)"
            placeholder="e.g. HSBCVNVX"
            value={bicCode}
            disabled={submitting}
            error={fieldErrors.bicCode}
            onChange={(e) => setBicCode(e.target.value)}
          />
        </div>

        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <Input
            id="cpty-risk-rating"
            label="Risk Rating (Optional)"
            placeholder="e.g. AA"
            value={riskRating}
            disabled={submitting}
            error={fieldErrors.riskRating}
            onChange={(e) => setRiskRating(e.target.value)}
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
        </div>

        <div className="flex justify-end gap-2 border-t border-stroke pt-3">
          <Button variant="secondary" size="small" disabled={submitting} onClick={onClose}>
            Cancel
          </Button>
          <Button type="submit" variant="primary" size="small" disabled={submitting}>
            {submitting ? 'Saving...' : isEdit ? 'Save Counterparty' : 'Create Counterparty'}
          </Button>
        </div>
      </form>
    </Modal>
  );
}
