import { Checkbox, Tag } from '@fluentui/react-components';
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
import { updateBookStpConfig } from '../api/referenceDataApi';
import type { BookItem } from '../types';

const MONETARY_AMOUNT_REGEX = /^[0-9]+(\.[0-9]{1,4})?$/;

export interface EditBookStpModalProps {
  book: BookItem;
  onSaved: (updated: BookItem) => void;
  onClose: () => void;
}

export function EditBookStpModal({ book, onSaved, onClose }: EditBookStpModalProps) {
  const [stpEnabled, setStpEnabled] = useState(book.stpEnabled);
  const [stpMaxAmountVnd, setStpMaxAmountVnd] = useState(book.stpMaxAmountVnd ?? '');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<ProblemDetailPayload | null>(null);

  const fieldErrors = error ? mapFieldErrors(error.errors) : {};

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setError(null);

    const trimmedAmount = stpMaxAmountVnd.trim();
    const isPositiveAmount =
      /^[0-9]{1,15}(\.[0-9]{1,4})?$/.test(trimmedAmount) && /[1-9]/.test(trimmedAmount);
    if (stpEnabled) {
      if (!trimmedAmount || !isPositiveAmount) {
        setError(
          createClientValidationProblem(
            'A strictly positive VND threshold is required when STP is enabled.',
            `/api/v1/reference-data/books/${book.bookId}/stp-config`,
            [
              {
                field: 'stpMaxAmountVnd',
                message: 'Enter a positive decimal string (max 15 integer digits, 4 decimals).',
              },
            ],
          ),
        );
        return;
      }
    } else if (trimmedAmount.length > 0 && !MONETARY_AMOUNT_REGEX.test(trimmedAmount)) {
      setError(
        createClientValidationProblem(
          'Invalid decimal format for STP max amount.',
          `/api/v1/reference-data/books/${book.bookId}/stp-config`,
          [{ field: 'stpMaxAmountVnd', message: 'Use digits with up to 4 decimals or leave blank.' }],
        ),
      );
      return;
    }

    setSubmitting(true);
    try {
      const updated = await updateBookStpConfig(book.bookId, {
        stpEnabled,
        stpMaxAmountVnd: trimmedAmount.length > 0 ? trimmedAmount : null,
        expectedVersion: book.version,
      });
      onSaved(updated);
    } catch (err) {
      setError(
        toProblemDetail(
          err,
          'Book STP Update Failed',
          'Could not save Book STP configuration.',
          `/api/v1/reference-data/books/${book.bookId}/stp-config`,
        ),
      );
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal
      titleId="edit-book-stp-title"
      title={`Configure Book STP — ${book.code}`}
      badges={
        <>
          <Tag size="extra-small" appearance="outline">
            Desk: {book.deskCode}
          </Tag>
          <Tag size="extra-small" appearance="outline">
            v{book.version}
          </Tag>
        </>
      }
      subtitle={<p className="text-xs text-ink-muted">{book.name}</p>}
      closeDisabled={submitting}
      onClose={onClose}
    >
      <form onSubmit={(e) => void handleSubmit(e)} className="space-y-4 pt-2">
        <StatusBanner tone="warning">
          Changes to Book STP configuration directly affect 4-eyes Maker-Checker routing (
          <code className="font-mono">ADR-0003</code>) and are written to the immutable audit trail.
        </StatusBanner>

        {error && <ErrorBanner problem={error} />}

        <div className="border-y border-stroke py-3">
          <Checkbox
            id="book-stp-enabled"
            label="Enable Straight-Through Processing (STP Auto-Booking)"
            checked={stpEnabled}
            disabled={submitting}
            onChange={(_ev, data) => setStpEnabled(Boolean(data.checked))}
          />
          <p className="mt-1 pl-7 text-xs text-ink-muted">
            When disabled, every deal on this book requires 4-eyes Checker approval regardless of
            amount.
          </p>
        </div>

        <Input
          id="book-stp-max-vnd"
          label="STP Max Threshold (VND)"
          value={stpMaxAmountVnd}
          onChange={(e) => setStpMaxAmountVnd(e.target.value)}
          disabled={submitting}
          placeholder="5000000000"
          className="[&_input]:text-right [&_input]:font-mono [&_input]:tabular-nums"
          error={fieldErrors.stpMaxAmountVnd}
          hint="Deals with VND equivalent exposure <= threshold auto-book as STP_AUTO. Cross pairs without an active VND rate fail-safe to 4-eyes."
        />

        <div className="flex flex-wrap items-center justify-end gap-2 border-t border-stroke pt-4">
          <Button variant="secondary" size="small" onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button type="submit" variant="primary" size="small" disabled={submitting}>
            {submitting ? 'Saving...' : 'Save STP Config'}
          </Button>
        </div>
      </form>
    </Modal>
  );
}
