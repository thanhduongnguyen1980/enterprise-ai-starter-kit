import type { components } from '../../api/generated/tfx-v1';
import type { BadgeTone } from '../../components/ui/StatusBadge';

export type TradeLifecycleStatus = components['schemas']['TradeLifecycleStatus'];
export type ApprovalMode = components['schemas']['ApprovalMode'];
export type LimitCheckStatus = components['schemas']['LimitCheckStatus'];
export type FxDirection = components['schemas']['FxDirection'];

export type FxDealSummary = components['schemas']['FxDealSummaryResponse'];
export type FxDealDetail = components['schemas']['FxDealDetailResponse'];
export type FxDealPage = components['schemas']['FxDealPageResponse'];
export type PendingApprovalSummary = components['schemas']['PendingApprovalSummaryResponse'];
export type FxDealLeg = components['schemas']['FxDealLegResponse'];
export type ContractualCashflow = components['schemas']['ContractualCashflowResponse'];
export type TradeEventItem = components['schemas']['TradeEventResponse'];

export type CreateFxDealRequest = components['schemas']['CreateFxDealRequest'];
export type UpdateFxDealRequest = components['schemas']['UpdateFxDealRequest'];
export type DealActionRequest = components['schemas']['DealActionRequest'];
export type DealReasonActionRequest = components['schemas']['DealReasonActionRequest'];

export const TRADE_STATUS_OPTIONS: readonly TradeLifecycleStatus[] = [
  'DRAFT',
  'PENDING_APPROVAL',
  'BOOKED',
  'REJECTED',
  'CANCELLED',
  'MATURED',
];

export function isTradeLifecycleStatus(value: string): value is TradeLifecycleStatus {
  return (TRADE_STATUS_OPTIONS as readonly string[]).includes(value);
}

export function isFxDirection(value: string): value is FxDirection {
  return value === 'BUY' || value === 'SELL';
}

export function tradeStatusTone(status: TradeLifecycleStatus): BadgeTone {
  switch (status) {
    case 'DRAFT':
      return 'neutral';
    case 'PENDING_APPROVAL':
      return 'warning';
    case 'BOOKED':
      return 'success';
    case 'REJECTED':
    case 'CANCELLED':
      return 'danger';
    case 'MATURED':
      return 'info';
  }
}

export function cashflowStatusTone(status: ContractualCashflow['status']): BadgeTone {
  return status === 'SCHEDULED' ? 'success' : 'danger';
}
