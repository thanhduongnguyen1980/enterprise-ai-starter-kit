import { Select as FluentSelect, Tag, makeStyles } from '@fluentui/react-components';
import { useEffect, useMemo, useRef, useState, type FormEvent } from 'react';
import { Button } from '../../../components/ui/Button';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
import { Input } from '../../../components/ui/Input';
import { Modal } from '../../../components/ui/Modal';
import { StatusBanner } from '../../../components/ui/StatusBanner';
import { formatMoneyString } from '../../../lib/formatMoney';
import {
  createClientValidationProblem,
  mapFieldErrors,
  toProblemDetail,
  type ProblemDetailPayload,
} from '../../../lib/problemDetailMapper';
import { calculateSpotDate } from '../../referencedata/api/referenceDataApi';
import type { BookItem, CounterpartyItem, CurrencyPairItem } from '../../referencedata/types';
import { createFxDeal, generateIdempotencyKey, updateFxDeal } from '../api/fxDealsApi';
import { isFxDirection, type FxDealDetail, type FxDirection } from '../types';

const AMOUNT_REGEX = /^[0-9]{1,15}(\.[0-9]{1,4})?$/;
const RATE_REGEX = /^[0-9]{1,13}(\.[0-9]{1,6})?$/;

function isPositiveDecimalString(value: string, pattern: RegExp): boolean {
  return pattern.test(value) && /[1-9]/.test(value);
}

const useStyles = makeStyles({
  fullWidth: {
    width: '100%',
  },
});

export interface FxDealCaptureModalProps {
  books: readonly BookItem[];
  currencyPairs: readonly CurrencyPairItem[];
  counterparties: readonly CounterpartyItem[];
  editingDeal?: FxDealDetail | null;
  onSaved: (deal: FxDealDetail, isEdit: boolean) => void;
  onClose: () => void;
}

export function FxDealCaptureModal({
  books,
  currencyPairs,
  counterparties,
  editingDeal = null,
  onSaved,
  onClose,
}: FxDealCaptureModalProps) {
  const styles = useStyles();
  const isEdit = editingDeal !== null;

  const matchedBook = editingDeal ? books.find((b) => b.code === editingDeal.bookCode) : books[0];
  const matchedCpty = editingDeal
    ? counterparties.find((c) => c.code === editingDeal.counterpartyCode)
    : counterparties[0];
  const initialPair = editingDeal?.currencyPair ?? currencyPairs[0]?.symbol ?? 'USD/VND';

  const [bookId, setBookId] = useState(matchedBook?.bookId ?? '');
  const [counterpartyId, setCounterpartyId] = useState(matchedCpty?.counterpartyId ?? '');
  const [currencyPair, setCurrencyPair] = useState(initialPair);
  const [direction, setDirection] = useState<FxDirection>(editingDeal?.direction ?? 'BUY');
  const [baseAmount, setBaseAmount] = useState(editingDeal?.baseAmount ?? '');
  const [dealRate, setDealRate] = useState(
    editingDeal?.dealRate ??
      currencyPairs.find((p) => p.symbol === initialPair)?.marketReferenceRate ??
      '',
  );
  const [valueDate, setValueDate] = useState(editingDeal?.valueDate ?? '');
  const [remarks, setRemarks] = useState(editingDeal?.remarks ?? '');
  const [spotDateHint, setSpotDateHint] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<ProblemDetailPayload | null>(null);

  const idempotencyKeyRef = useRef<string>(generateIdempotencyKey());
  const selectedPair = useMemo(
    () => currencyPairs.find((p) => p.symbol === currencyPair) ?? null,
    [currencyPairs, currencyPair],
  );
  const selectedBook = useMemo(
    () => books.find((b) => b.bookId === bookId) ?? null,
    [books, bookId],
  );

  // Auto-calculate server-authoritative Spot Value Date when capturing a new deal
  useEffect(() => {
    if (!currencyPair) {
      return;
    }
    let cancelled = false;
    void calculateSpotDate(currencyPair)
      .then((res) => {
        if (cancelled) return;
        setSpotDateHint(`Standard spot date: ${res.spotValueDate} (T+${res.spotLagDays})`);
        if (!isEdit) {
          setValueDate((prev) => (prev.length === 0 ? res.spotValueDate : prev));
        }
      })
      .catch(() => {
        if (!cancelled) {
          setSpotDateHint(null);
        }
      });
    return () => {
      cancelled = true;
    };
  }, [currencyPair, isEdit]);

  const fieldErrors = error ? mapFieldErrors(error.errors) : {};

  function handlePairChange(nextPair: string) {
    setCurrencyPair(nextPair);
    idempotencyKeyRef.current = generateIdempotencyKey();
    const pairMeta = currencyPairs.find((p) => p.symbol === nextPair);
    if (!isEdit && pairMeta?.marketReferenceRate) {
      setDealRate(pairMeta.marketReferenceRate);
    }
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setError(null);

    const validationErrors: { field: string; message: string }[] = [];
    if (!bookId) validationErrors.push({ field: 'bookId', message: 'Select a trading book.' });
    if (!counterpartyId) {
      validationErrors.push({ field: 'counterpartyId', message: 'Select a counterparty.' });
    }
    if (!currencyPair) {
      validationErrors.push({ field: 'currencyPair', message: 'Select a currency pair.' });
    }
    const trimmedAmount = baseAmount.trim();
    if (!trimmedAmount || !isPositiveDecimalString(trimmedAmount, AMOUNT_REGEX)) {
      validationErrors.push({
        field: 'baseAmount',
        message: 'Enter a positive decimal string (max 15 integer digits, 4 decimals).',
      });
    }
    const trimmedRate = dealRate.trim();
    if (!trimmedRate || !isPositiveDecimalString(trimmedRate, RATE_REGEX)) {
      validationErrors.push({
        field: 'dealRate',
        message: 'Enter a positive FX rate (max 13 integer digits, 6 decimals).',
      });
    }
    if (!valueDate.trim()) {
      validationErrors.push({ field: 'valueDate', message: 'Value date (YYYY-MM-DD) is required.' });
    }

    if (validationErrors.length > 0) {
      setError(
        createClientValidationProblem(
          'Please correct the highlighted FX Spot deal fields.',
          '/api/v1/fx-deals',
          validationErrors,
        ),
      );
      return;
    }

    setSubmitting(true);
    try {
      const saved =
        isEdit && editingDeal
          ? await updateFxDeal(editingDeal.dealId, {
              bookId,
              counterpartyId,
              currencyPair,
              direction,
              baseAmount: trimmedAmount,
              dealRate: trimmedRate,
              valueDate: valueDate.trim(),
              remarks: remarks.trim().length > 0 ? remarks.trim() : null,
              expectedVersion: editingDeal.version,
            })
          : await createFxDeal(
              {
                bookId,
                counterpartyId,
                currencyPair,
                direction,
                baseAmount: trimmedAmount,
                dealRate: trimmedRate,
                valueDate: valueDate.trim(),
                remarks: remarks.trim().length > 0 ? remarks.trim() : null,
              },
              idempotencyKeyRef.current,
            );
      onSaved(saved, isEdit);
    } catch (err) {
      setError(
        toProblemDetail(
          err,
          isEdit ? 'Failed to Update FX Deal' : 'Failed to Capture FX Deal',
          'Could not save the FX Spot deal.',
          isEdit && editingDeal ? `/api/v1/fx-deals/${editingDeal.dealId}` : '/api/v1/fx-deals',
        ),
      );
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal
      titleId="fx-deal-capture-title"
      title={isEdit && editingDeal ? `Edit Draft Deal — ${editingDeal.dealRef}` : 'Capture FX Spot Deal'}
      maxWidthClass="max-w-4xl"
      badges={
        selectedBook ? (
          <>
            <Tag size="extra-small" appearance="outline">
              Desk: {selectedBook.deskCode}
            </Tag>
            <Tag size="extra-small" appearance="outline">
              {selectedBook.stpEnabled && selectedBook.stpMaxAmountVnd
                ? `STP <= ${formatMoneyString(selectedBook.stpMaxAmountVnd, 'VND')}`
                : '4-Eyes Maker-Checker'}
            </Tag>
          </>
        ) : undefined
      }
      subtitle={
        <p className="text-xs text-ink-muted">
          Amounts and rates are transmitted as exact decimal strings; server calculates quote amount
          using <code className="font-mono">BigDecimal (HALF_UP)</code> and validates holiday
          calendars.
        </p>
      }
      closeDisabled={submitting}
      onClose={onClose}
    >
      <form onSubmit={(e) => void handleSubmit(e)} className="space-y-5 pt-2">
        {books.length === 0 && (
          <StatusBanner tone="warning">
            No active trading books are available in your Desk scope. Contact a System Administrator.
          </StatusBanner>
        )}

        {error && <ErrorBanner problem={error} />}

        <div className="grid grid-cols-1 gap-x-8 gap-y-4 md:grid-cols-2">
          <div className="space-y-1.5">
            <label htmlFor="fx-capture-book" className="block text-sm font-medium text-ink">
              Trading Book
            </label>
            <FluentSelect
              id="fx-capture-book"
              className={styles.fullWidth}
              value={bookId}
              disabled={submitting || books.length === 0}
              onChange={(_ev, data) => {
                setBookId(data.value);
                idempotencyKeyRef.current = generateIdempotencyKey();
              }}
            >
              <option value="">Select book...</option>
              {books.map((book) => (
                <option key={book.bookId} value={book.bookId}>
                  {book.code} — {book.deskCode} ({book.name})
                </option>
              ))}
            </FluentSelect>
            {fieldErrors.bookId && (
              <p role="alert" className="text-xs font-medium text-status-danger-fg">
                {fieldErrors.bookId}
              </p>
            )}
          </div>

          <div className="space-y-1.5">
            <label htmlFor="fx-capture-counterparty" className="block text-sm font-medium text-ink">
              Counterparty
            </label>
            <FluentSelect
              id="fx-capture-counterparty"
              className={styles.fullWidth}
              value={counterpartyId}
              disabled={submitting || counterparties.length === 0}
              onChange={(_ev, data) => {
                setCounterpartyId(data.value);
                idempotencyKeyRef.current = generateIdempotencyKey();
              }}
            >
              <option value="">Select counterparty...</option>
              {counterparties.map((cpty) => (
                <option key={cpty.counterpartyId} value={cpty.counterpartyId}>
                  {cpty.code} — {cpty.legalName}
                </option>
              ))}
            </FluentSelect>
            {fieldErrors.counterpartyId && (
              <p role="alert" className="text-xs font-medium text-status-danger-fg">
                {fieldErrors.counterpartyId}
              </p>
            )}
          </div>

          <div className="space-y-1.5">
            <label htmlFor="fx-capture-pair" className="block text-sm font-medium text-ink">
              Currency Pair
            </label>
            <FluentSelect
              id="fx-capture-pair"
              className={styles.fullWidth}
              value={currencyPair}
              disabled={submitting || currencyPairs.length === 0}
              onChange={(_ev, data) => handlePairChange(data.value)}
            >
              {currencyPairs.map((pair) => (
                <option key={pair.pairId} value={pair.symbol}>
                  {pair.symbol} (T+{pair.spotLagDays})
                </option>
              ))}
            </FluentSelect>
          </div>

          <div className="space-y-1.5">
            <label htmlFor="fx-capture-direction" className="block text-sm font-medium text-ink">
              Direction (Base Currency)
            </label>
            <FluentSelect
              id="fx-capture-direction"
              className={styles.fullWidth}
              value={direction}
              disabled={submitting}
              onChange={(_ev, data) => {
                if (isFxDirection(data.value)) {
                  setDirection(data.value);
                  idempotencyKeyRef.current = generateIdempotencyKey();
                }
              }}
            >
              <option value="BUY">BUY ({selectedPair?.baseCurrency ?? 'BASE'})</option>
              <option value="SELL">SELL ({selectedPair?.baseCurrency ?? 'BASE'})</option>
            </FluentSelect>
          </div>

          <Input
            id="fx-capture-base-amount"
            label={`Base Amount (${selectedPair?.baseCurrency ?? 'CCY'})`}
            value={baseAmount}
            disabled={submitting}
            placeholder="1000000.00"
            onChange={(e) => {
              setBaseAmount(e.target.value);
              idempotencyKeyRef.current = generateIdempotencyKey();
            }}
            className="[&_input]:text-right [&_input]:font-mono [&_input]:tabular-nums"
            error={fieldErrors.baseAmount}
            hint="Decimal string sent directly to backend BigDecimal."
          />

          <Input
            id="fx-capture-deal-rate"
            label="Agreed Spot Rate"
            value={dealRate}
            disabled={submitting}
            placeholder="25400.000000"
            onChange={(e) => {
              setDealRate(e.target.value);
              idempotencyKeyRef.current = generateIdempotencyKey();
            }}
            className="[&_input]:text-right [&_input]:font-mono [&_input]:tabular-nums"
            error={fieldErrors.dealRate}
            hint={
              selectedPair?.marketReferenceRate
                ? `Market ref ${selectedPair.marketReferenceRate} (±${selectedPair.maxToleranceBps} bps)`
                : 'Validated against server tolerance band.'
            }
          />

          <Input
            id="fx-capture-value-date"
            label="Value Date (YYYY-MM-DD)"
            type="date"
            value={valueDate}
            disabled={submitting}
            onChange={(e) => {
              setValueDate(e.target.value);
              idempotencyKeyRef.current = generateIdempotencyKey();
            }}
            error={fieldErrors.valueDate}
            hint={spotDateHint ?? 'Must be a joint business day for both currencies.'}
          />

          <Input
            id="fx-capture-remarks"
            label="Remarks (Optional)"
            value={remarks}
            disabled={submitting}
            maxLength={500}
            placeholder="Client hedge / interbank quote ref"
            onChange={(e) => {
              setRemarks(e.target.value);
              idempotencyKeyRef.current = generateIdempotencyKey();
            }}
            error={fieldErrors.remarks}
          />
        </div>

        <div className="flex flex-wrap items-center justify-between gap-3 border-t border-stroke pt-4">
          <div className="text-xs text-ink-muted">
            {isEdit
              ? `Optimistic lock version: v${editingDeal?.version ?? 0}`
              : 'Idempotency-Key attached automatically (ADR-0005).'}
          </div>
          <div className="flex items-center gap-2">
            <Button variant="secondary" size="small" onClick={onClose} disabled={submitting}>
              Cancel
            </Button>
            <Button
              type="submit"
              variant="primary"
              size="small"
              disabled={
                submitting ||
                books.length === 0 ||
                counterparties.length === 0 ||
                currencyPairs.length === 0
              }
            >
              {submitting ? 'Saving...' : isEdit ? 'Save Draft Changes' : 'Capture Draft Deal'}
            </Button>
          </div>
        </div>
      </form>
    </Modal>
  );
}
