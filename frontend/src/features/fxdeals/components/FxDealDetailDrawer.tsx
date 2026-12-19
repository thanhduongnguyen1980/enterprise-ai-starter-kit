import {
  DrawerBody,
  DrawerHeader,
  DrawerHeaderTitle,
  Button as FluentButton,
  OverlayDrawer,
  Spinner,
  Table,
  TableBody,
  TableCell,
  TableHeader,
  TableHeaderCell,
  TableRow,
  Tag,
  mergeClasses,
} from '@fluentui/react-components';
import {
  Checkmark20Regular,
  Dismiss20Regular,
  Edit20Regular,
  Prohibited20Regular,
  Send20Regular,
} from '@fluentui/react-icons';
import { useEffect, useRef, useState } from 'react';
import { Button } from '../../../components/ui/Button';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
import { useFlatTableStyles } from '../../../components/ui/flatTableStyles';
import { Input } from '../../../components/ui/Input';
import { StatusBadge } from '../../../components/ui/StatusBadge';
import { StatusBanner } from '../../../components/ui/StatusBanner';
import { formatMoneyString } from '../../../lib/formatMoney';
import { formatUtcDateTime } from '../../../lib/formatUtcDate';
import {
  createClientValidationProblem,
  toProblemDetail,
  type ProblemDetailPayload,
} from '../../../lib/problemDetailMapper';
import { useAuth } from '../../auth/context/AuthProvider';
import {
  approveFxDeal,
  cancelFxDeal,
  generateIdempotencyKey,
  getFxDeal,
  rejectFxDeal,
  submitFxDeal,
} from '../api/fxDealsApi';
import { cashflowStatusTone, tradeStatusTone, type FxDealDetail } from '../types';

export interface FxDealDetailDrawerProps {
  dealId: string;
  onEditDraft: (deal: FxDealDetail) => void;
  onMutated: (deal: FxDealDetail, message: string) => void;
  onClose: () => void;
}

type PendingReasonAction = 'reject' | 'cancel' | null;

export function FxDealDetailDrawer({
  dealId,
  onEditDraft,
  onMutated,
  onClose,
}: FxDealDetailDrawerProps) {
  const tableStyles = useFlatTableStyles();
  const { user, hasAuthority } = useAuth();

  const [deal, setDeal] = useState<FxDealDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [busyAction, setBusyAction] = useState<string | null>(null);
  const [reasonMode, setReasonMode] = useState<PendingReasonAction>(null);
  const [reasonText, setReasonText] = useState('');
  const [error, setError] = useState<ProblemDetailPayload | null>(null);

  // Synchronous ref-backed Idempotency-Key storage per action+payload fingerprint (prevents rapid-retry races).
  const idempotencyKeysRef = useRef<Record<string, { key: string; fingerprint: string }>>({});

  function getIdempotencyKey(action: string, fingerprint: string): string {
    const existing = idempotencyKeysRef.current[action];
    if (!existing || existing.fingerprint !== fingerprint) {
      const created = { key: generateIdempotencyKey(), fingerprint };
      idempotencyKeysRef.current[action] = created;
      return created.key;
    }
    return existing.key;
  }

  function clearIdempotencyKey(action: string) {
    delete idempotencyKeysRef.current[action];
  }

  useEffect(() => {
    const controller = new AbortController();
    idempotencyKeysRef.current = {};
    setLoading(true);
    setError(null);
    setReasonMode(null);
    setReasonText('');

    void getFxDeal(dealId, controller.signal)
      .then((detail) => setDeal(detail))
      .catch((err) => {
        if (controller.signal.aborted) return;
        setError(
          toProblemDetail(
            err,
            'Failed to Load Deal Detail',
            'Could not retrieve FX Spot deal details.',
            `/api/v1/fx-deals/${dealId}`,
          ),
        );
      })
      .finally(() => {
        if (!controller.signal.aborted) {
          setLoading(false);
        }
      });

    return () => controller.abort();
  }, [dealId]);

  const isCreator = deal !== null && user !== null && deal.createdBy === user.userId;
  const canEditDraft = deal?.tradeStatus === 'DRAFT' && hasAuthority('FX_DEAL_UPDATE');
  const canSubmit = deal?.tradeStatus === 'DRAFT' && hasAuthority('FX_DEAL_SUBMIT');
  const canApproveOrReject =
    deal?.tradeStatus === 'PENDING_APPROVAL' && hasAuthority('FX_DEAL_APPROVE') && !isCreator;
  const blockedSelfApproval =
    deal?.tradeStatus === 'PENDING_APPROVAL' && hasAuthority('FX_DEAL_APPROVE') && isCreator;
  const canCancel =
    deal !== null &&
    (((deal.tradeStatus === 'DRAFT' || deal.tradeStatus === 'PENDING_APPROVAL') &&
      hasAuthority('FX_DEAL_CANCEL')) ||
      (deal.tradeStatus === 'BOOKED' && hasAuthority('FX_DEAL_CANCEL_BOOKED')));

  async function handleSubmitDeal() {
    if (!deal) return;
    setBusyAction('submit');
    setError(null);
    try {
      const updated = await submitFxDeal(
        deal.dealId,
        { expectedVersion: deal.version, reason: null },
        getIdempotencyKey('submit', `${deal.dealId}:${deal.version}`),
      );
      setDeal(updated);
      clearIdempotencyKey('submit');
      onMutated(
        updated,
        updated.tradeStatus === 'BOOKED'
          ? `Deal ${updated.dealRef} auto-booked via STP (STP_AUTO).`
          : `Deal ${updated.dealRef} submitted for 4-eyes approval.`,
      );
    } catch (err) {
      setError(
        toProblemDetail(
          err,
          'Submit Failed',
          'Could not submit FX Spot deal.',
          `/api/v1/fx-deals/${deal.dealId}/submit`,
        ),
      );
    } finally {
      setBusyAction(null);
    }
  }

  async function handleApproveDeal() {
    if (!deal) return;
    setBusyAction('approve');
    setError(null);
    try {
      const updated = await approveFxDeal(
        deal.dealId,
        { expectedVersion: deal.version, reason: null },
        getIdempotencyKey('approve', `${deal.dealId}:${deal.version}`),
      );
      setDeal(updated);
      clearIdempotencyKey('approve');
      onMutated(updated, `Deal ${updated.dealRef} approved and BOOKED (2 cashflows generated).`);
    } catch (err) {
      setError(
        toProblemDetail(
          err,
          'Approve Failed',
          'Could not approve FX Spot deal.',
          `/api/v1/fx-deals/${deal.dealId}/approve`,
        ),
      );
    } finally {
      setBusyAction(null);
    }
  }

  async function handleConfirmReasonAction() {
    if (!deal || !reasonMode) return;
    const trimmed = reasonText.trim();
    if (trimmed.length < 3) {
      setError(
        createClientValidationProblem(
          'A reason of at least 3 characters is required.',
          `/api/v1/fx-deals/${deal.dealId}/${reasonMode}`,
          [{ field: 'reason', message: 'Enter at least 3 characters.' }],
        ),
      );
      return;
    }

    setBusyAction(reasonMode);
    setError(null);
    try {
      const updated =
        reasonMode === 'reject'
          ? await rejectFxDeal(
              deal.dealId,
              { expectedVersion: deal.version, reason: trimmed },
              getIdempotencyKey('reject', `${deal.dealId}:${deal.version}:${trimmed}`),
            )
          : await cancelFxDeal(
              deal.dealId,
              { expectedVersion: deal.version, reason: trimmed },
              getIdempotencyKey('cancel', `${deal.dealId}:${deal.version}:${trimmed}`),
            );
      setDeal(updated);
      clearIdempotencyKey(reasonMode);
      setReasonMode(null);
      setReasonText('');
      onMutated(
        updated,
        reasonMode === 'reject'
          ? `Deal ${updated.dealRef} rejected.`
          : `Deal ${updated.dealRef} cancelled.`,
      );
    } catch (err) {
      setError(
        toProblemDetail(
          err,
          reasonMode === 'reject' ? 'Reject Failed' : 'Cancel Failed',
          `Could not ${reasonMode} FX Spot deal.`,
          `/api/v1/fx-deals/${deal.dealId}/${reasonMode}`,
        ),
      );
    } finally {
      setBusyAction(null);
    }
  }

  return (
    <OverlayDrawer
      position="end"
      open
      size="large"
      onOpenChange={(_ev, data) => {
        if (!data.open && busyAction === null) {
          onClose();
        }
      }}
    >
      <DrawerHeader className="border-b border-stroke">
        <DrawerHeaderTitle
          action={
            <FluentButton
              appearance="subtle"
              aria-label="Close deal inspector"
              icon={<Dismiss20Regular />}
              disabled={busyAction !== null}
              onClick={onClose}
            />
          }
        >
          {deal ? `FX Spot Inspector — ${deal.dealRef}` : 'FX Spot Inspector'}
        </DrawerHeaderTitle>
      </DrawerHeader>

      <DrawerBody className="space-y-5 py-4">
        {error && <ErrorBanner problem={error} />}

        {loading ? (
          <div
            role="status"
            className="flex items-center justify-center gap-2 py-12 text-sm text-ink-muted"
          >
            <Spinner size="small" aria-hidden="true" />
            <span>Loading FX Spot deal detail...</span>
          </div>
        ) : !deal ? (
          <div className="border-y border-stroke py-8 text-center text-sm text-ink-muted">
            Deal details are unavailable.
          </div>
        ) : (
          <>
            {/* Status & Control Strip */}
            <div className="flex flex-wrap items-center gap-2 border-b border-stroke pb-3">
              <StatusBadge tone={tradeStatusTone(deal.tradeStatus)} size="medium">
                {deal.tradeStatus}
              </StatusBadge>
              <Tag size="small" appearance="outline">
                {deal.approvalMode}
              </Tag>
              <Tag size="small" appearance="outline">
                Limit: {deal.limitCheckStatus}
              </Tag>
              <Tag size="small" appearance="outline">
                Settlement: {deal.settlementStatus}
              </Tag>
              <Tag size="small" appearance="outline">
                Accounting: {deal.accountingStatus}
              </Tag>
              <Tag size="small" appearance="outline">
                Desk: {deal.deskCode}
              </Tag>
            </div>

            {blockedSelfApproval && (
              <StatusBanner tone="info">
                4-Eyes Maker-Checker (<code className="font-mono">BR-SOD-01</code>): You created
                this deal, so another Supervisor in Desk{' '}
                <code className="font-mono">{deal.deskCode}</code> must approve or reject it.
              </StatusBanner>
            )}

            {/* Workflow Actions */}
            {(canEditDraft || canSubmit || canApproveOrReject || canCancel) && (
              <div className="space-y-3 border-b border-stroke pb-4">
                <div className="flex flex-wrap items-center gap-2">
                  {canEditDraft && (
                    <Button
                      variant="secondary"
                      size="small"
                      icon={<Edit20Regular />}
                      disabled={busyAction !== null}
                      onClick={() => onEditDraft(deal)}
                    >
                      Edit Draft
                    </Button>
                  )}
                  {canSubmit && (
                    <Button
                      variant="primary"
                      size="small"
                      icon={<Send20Regular />}
                      disabled={busyAction !== null}
                      onClick={() => void handleSubmitDeal()}
                    >
                      {busyAction === 'submit' ? 'Submitting...' : 'Submit Deal'}
                    </Button>
                  )}
                  {canApproveOrReject && (
                    <>
                      <Button
                        variant="primary"
                        size="small"
                        icon={<Checkmark20Regular />}
                        disabled={busyAction !== null}
                        onClick={() => void handleApproveDeal()}
                      >
                        {busyAction === 'approve' ? 'Approving...' : 'Approve (4-Eyes)'}
                      </Button>
                      <Button
                        variant="danger"
                        size="small"
                        icon={<Prohibited20Regular />}
                        disabled={busyAction !== null}
                        onClick={() => {
                          setReasonMode('reject');
                          setReasonText('');
                          setError(null);
                        }}
                      >
                        Reject
                      </Button>
                    </>
                  )}
                  {canCancel && (
                    <Button
                      variant="danger"
                      size="small"
                      disabled={busyAction !== null}
                      onClick={() => {
                        setReasonMode('cancel');
                        setReasonText('');
                        setError(null);
                      }}
                    >
                      {deal.tradeStatus === 'BOOKED' ? 'Cancel Booked Deal' : 'Cancel Deal'}
                    </Button>
                  )}
                </div>

                {reasonMode && (
                  <div className="space-y-2 border-t border-stroke pt-3">
                    <Input
                      id="fx-action-reason"
                      label={
                        reasonMode === 'reject'
                          ? 'Rejection Reason (Required)'
                          : 'Cancellation Reason (Required)'
                      }
                      value={reasonText}
                      maxLength={500}
                      disabled={busyAction !== null}
                      placeholder="Provide audit reason (min 3 characters)..."
                      onChange={(e) => setReasonText(e.target.value)}
                    />
                    <div className="flex items-center justify-end gap-2">
                      <Button
                        variant="secondary"
                        size="small"
                        disabled={busyAction !== null}
                        onClick={() => setReasonMode(null)}
                      >
                        Dismiss
                      </Button>
                      <Button
                        variant="danger"
                        size="small"
                        disabled={busyAction !== null}
                        onClick={() => void handleConfirmReasonAction()}
                      >
                        {busyAction ? 'Processing...' : reasonMode === 'reject' ? 'Confirm Reject' : 'Confirm Cancel'}
                      </Button>
                    </div>
                  </div>
                )}
              </div>
            )}

            {/* Trade Economics */}
            <section className="space-y-2 border-b border-stroke pb-4">
              <h3 className="text-xs font-semibold text-ink-muted">Trade Economics</h3>
              <dl className="grid grid-cols-2 gap-x-6 gap-y-2 text-sm sm:grid-cols-3">
                <div>
                  <dt className="text-xs text-ink-muted">Pair / Direction</dt>
                  <dd className="font-semibold text-ink">
                    {deal.currencyPair} · {deal.direction}
                  </dd>
                </div>
                <div>
                  <dt className="text-xs text-ink-muted">Base Amount</dt>
                  <dd className="font-mono font-semibold tabular-nums text-ink">
                    {formatMoneyString(deal.baseAmount, deal.baseCurrency)}
                  </dd>
                </div>
                <div>
                  <dt className="text-xs text-ink-muted">Spot Rate</dt>
                  <dd className="font-mono font-semibold tabular-nums text-ink">{deal.dealRate}</dd>
                </div>
                <div>
                  <dt className="text-xs text-ink-muted">Quote Amount</dt>
                  <dd className="font-mono font-semibold tabular-nums text-ink">
                    {formatMoneyString(deal.quoteAmount, deal.quoteCurrency)}
                  </dd>
                </div>
                <div>
                  <dt className="text-xs text-ink-muted">Trade / Value Date</dt>
                  <dd className="font-mono text-xs tabular-nums text-ink">
                    {deal.tradeDate} → {deal.valueDate}
                  </dd>
                </div>
                <div>
                  <dt className="text-xs text-ink-muted">Book / Counterparty</dt>
                  <dd className="font-mono text-xs text-ink">
                    {deal.bookCode} · {deal.counterpartyCode}
                  </dd>
                </div>
              </dl>
              {deal.remarks && (
                <p className="pt-1 text-xs text-ink-secondary">
                  <span className="font-medium text-ink">Remarks:</span> {deal.remarks}
                </p>
              )}
              {deal.rejectionReason && (
                <p className="text-xs text-status-danger-fg">
                  <span className="font-medium">Rejection Reason:</span> {deal.rejectionReason}
                </p>
              )}
              {deal.cancellationReason && (
                <p className="text-xs text-status-danger-fg">
                  <span className="font-medium">Cancellation Reason:</span> {deal.cancellationReason}
                </p>
              )}
            </section>

            {/* Deal Legs Table */}
            <section className="space-y-2">
              <h3 className="text-xs font-semibold text-ink-muted">
                Deal Legs ({deal.legs.length})
              </h3>
              <div className="w-full max-w-full overflow-x-auto pb-1">
                <Table
                  size="small"
                  aria-label="FX Spot deal legs"
                  className={mergeClasses(tableStyles.table, tableStyles.minW520)}
                >
                  <TableHeader>
                    <TableRow>
                      <TableHeaderCell className={tableStyles.headerCell}>Leg</TableHeaderCell>
                      <TableHeaderCell className={tableStyles.headerCell}>Role</TableHeaderCell>
                      <TableHeaderCell className={tableStyles.headerCell}>Pay / Receive</TableHeaderCell>
                      <TableHeaderCell
                        className={mergeClasses(tableStyles.headerCell, tableStyles.headerCellRight)}
                      >
                        Amount
                      </TableHeaderCell>
                      <TableHeaderCell
                        className={mergeClasses(tableStyles.headerCell, tableStyles.headerCellRight)}
                      >
                        Value Date
                      </TableHeaderCell>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {deal.legs.map((leg) => (
                      <TableRow key={leg.legNumber} className="hover:bg-surface-subtle">
                        <TableCell className={mergeClasses(tableStyles.cell, 'font-mono text-xs')}>
                          #{leg.legNumber}
                        </TableCell>
                        <TableCell className={mergeClasses(tableStyles.cell, 'text-xs text-ink-secondary')}>
                          {leg.legRole}
                        </TableCell>
                        <TableCell className={tableStyles.cell}>
                          <Tag size="extra-small" appearance="outline">
                            {leg.payReceive}
                          </Tag>
                        </TableCell>
                        <TableCell
                          className={mergeClasses(
                            tableStyles.cell,
                            'whitespace-nowrap text-right font-mono text-xs tabular-nums text-ink',
                          )}
                        >
                          {formatMoneyString(leg.amount, leg.currency)}
                        </TableCell>
                        <TableCell
                          className={mergeClasses(
                            tableStyles.cell,
                            'whitespace-nowrap text-right font-mono text-xs tabular-nums text-ink-muted',
                          )}
                        >
                          {leg.valueDate}
                        </TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              </div>
            </section>

            {/* Contractual Cashflows Table */}
            <section className="space-y-2">
              <h3 className="text-xs font-semibold text-ink-muted">
                Contractual Cashflows ({deal.contractualCashflows.length})
              </h3>
              {deal.contractualCashflows.length === 0 ? (
                <div className="border-y border-stroke py-4 text-xs text-ink-muted">
                  Contractual cashflows are generated once the deal is BOOKED (4-eyes or STP).
                </div>
              ) : (
                <div className="w-full max-w-full overflow-x-auto pb-1">
                  <Table
                    size="small"
                    aria-label="Contractual cashflows"
                    className={mergeClasses(tableStyles.table, tableStyles.minW520)}
                  >
                    <TableHeader>
                      <TableRow>
                        <TableHeaderCell className={tableStyles.headerCell}>Direction</TableHeaderCell>
                        <TableHeaderCell
                          className={mergeClasses(tableStyles.headerCell, tableStyles.headerCellRight)}
                        >
                          Amount
                        </TableHeaderCell>
                        <TableHeaderCell
                          className={mergeClasses(tableStyles.headerCell, tableStyles.headerCellRight)}
                        >
                          Value Date
                        </TableHeaderCell>
                        <TableHeaderCell className={tableStyles.headerCell}>Status</TableHeaderCell>
                      </TableRow>
                    </TableHeader>
                    <TableBody>
                      {deal.contractualCashflows.map((cf) => (
                        <TableRow key={cf.cashflowId} className="hover:bg-surface-subtle">
                          <TableCell className={tableStyles.cell}>
                            <Tag size="extra-small" appearance="outline">
                              {cf.direction}
                            </Tag>
                          </TableCell>
                          <TableCell
                            className={mergeClasses(
                              tableStyles.cell,
                              'whitespace-nowrap text-right font-mono text-xs tabular-nums text-ink',
                            )}
                          >
                            {formatMoneyString(cf.amount, cf.currency)}
                          </TableCell>
                          <TableCell
                            className={mergeClasses(
                              tableStyles.cell,
                              'whitespace-nowrap text-right font-mono text-xs tabular-nums text-ink-muted',
                            )}
                          >
                            {cf.valueDate}
                          </TableCell>
                          <TableCell className={tableStyles.cell}>
                            <StatusBadge tone={cashflowStatusTone(cf.status)}>{cf.status}</StatusBadge>
                          </TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                </div>
              )}
            </section>

            {/* Trade Event History Table */}
            <section className="space-y-2">
              <h3 className="text-xs font-semibold text-ink-muted">
                Trade Lifecycle Events ({deal.tradeEvents.length})
              </h3>
              <div className="w-full max-w-full overflow-x-auto pb-1">
                <Table
                  size="small"
                  aria-label="Trade event history"
                  className={mergeClasses(tableStyles.table, tableStyles.minW560)}
                >
                  <TableHeader>
                    <TableRow>
                      <TableHeaderCell className={tableStyles.headerCell}>Event</TableHeaderCell>
                      <TableHeaderCell className={tableStyles.headerCell}>Transition</TableHeaderCell>
                      <TableHeaderCell className={tableStyles.headerCell}>Reason</TableHeaderCell>
                      <TableHeaderCell
                        className={mergeClasses(tableStyles.headerCell, tableStyles.headerCellRight)}
                      >
                        Occurred (UTC)
                      </TableHeaderCell>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {deal.tradeEvents.map((ev) => (
                      <TableRow key={ev.eventId} className="hover:bg-surface-subtle">
                        <TableCell
                          className={mergeClasses(
                            tableStyles.cell,
                            'whitespace-nowrap font-mono text-xs font-semibold text-ink',
                          )}
                        >
                          {ev.eventType}
                        </TableCell>
                        <TableCell
                          className={mergeClasses(
                            tableStyles.cell,
                            'whitespace-nowrap font-mono text-xs text-ink-secondary',
                          )}
                        >
                          {ev.fromStatus ? `${ev.fromStatus} → ${ev.toStatus}` : ev.toStatus}
                        </TableCell>
                        <TableCell className={mergeClasses(tableStyles.cell, 'text-xs text-ink-muted')}>
                          {ev.reason ?? '—'}
                        </TableCell>
                        <TableCell
                          className={mergeClasses(
                            tableStyles.cell,
                            'whitespace-nowrap text-right font-mono text-xs tabular-nums text-ink-muted',
                          )}
                        >
                          {formatUtcDateTime(ev.occurredAtUtc)}
                        </TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              </div>
            </section>
          </>
        )}
      </DrawerBody>
    </OverlayDrawer>
  );
}
