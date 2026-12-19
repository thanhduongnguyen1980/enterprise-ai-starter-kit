import { apiFetch } from '../../../api/client';
import type {
  CreateFxDealRequest,
  DealActionRequest,
  DealReasonActionRequest,
  FxDealDetail,
  FxDealPage,
  PendingApprovalSummary,
  TradeLifecycleStatus,
  UpdateFxDealRequest,
} from '../types';

export interface ListFxDealsParams {
  status?: TradeLifecycleStatus;
  currencyPair?: string;
  bookId?: string;
  counterpartyId?: string;
  tradeDateFrom?: string;
  tradeDateTo?: string;
  page?: number;
  size?: number;
}

export function generateIdempotencyKey(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  const bytes = new Uint8Array(16);
  crypto.getRandomValues(bytes);
  return Array.from(bytes, (b) => b.toString(16).padStart(2, '0')).join('');
}

export function listFxDeals(
  params: ListFxDealsParams = {},
  signal?: AbortSignal,
): Promise<FxDealPage> {
  const search = new URLSearchParams();
  if (params.status) search.set('status', params.status);
  if (params.currencyPair) search.set('currencyPair', params.currencyPair);
  if (params.bookId) search.set('bookId', params.bookId);
  if (params.counterpartyId) search.set('counterpartyId', params.counterpartyId);
  if (params.tradeDateFrom) search.set('tradeDateFrom', params.tradeDateFrom);
  if (params.tradeDateTo) search.set('tradeDateTo', params.tradeDateTo);
  search.set('page', String(params.page ?? 0));
  search.set('size', String(params.size ?? 20));
  return apiFetch<FxDealPage>(`/api/v1/fx-deals?${search.toString()}`, { signal });
}

export function getFxDeal(dealId: string, signal?: AbortSignal): Promise<FxDealDetail> {
  return apiFetch<FxDealDetail>(`/api/v1/fx-deals/${dealId}`, { signal });
}

export function getPendingApprovals(
  limit = 5,
  signal?: AbortSignal,
): Promise<PendingApprovalSummary> {
  const search = new URLSearchParams({ limit: String(limit) });
  return apiFetch<PendingApprovalSummary>(`/api/v1/fx-deals/pending-approvals?${search.toString()}`, {
    signal,
  });
}

export function createFxDeal(
  payload: CreateFxDealRequest,
  idempotencyKey: string,
): Promise<FxDealDetail> {
  return apiFetch<FxDealDetail>('/api/v1/fx-deals', {
    method: 'POST',
    body: payload,
    idempotencyKey,
  });
}

export function updateFxDeal(
  dealId: string,
  payload: UpdateFxDealRequest,
): Promise<FxDealDetail> {
  return apiFetch<FxDealDetail>(`/api/v1/fx-deals/${dealId}`, {
    method: 'PUT',
    body: payload,
  });
}

export function submitFxDeal(
  dealId: string,
  payload: DealActionRequest,
  idempotencyKey: string,
): Promise<FxDealDetail> {
  return apiFetch<FxDealDetail>(`/api/v1/fx-deals/${dealId}/submit`, {
    method: 'POST',
    body: payload,
    idempotencyKey,
  });
}

export function approveFxDeal(
  dealId: string,
  payload: DealActionRequest,
  idempotencyKey: string,
): Promise<FxDealDetail> {
  return apiFetch<FxDealDetail>(`/api/v1/fx-deals/${dealId}/approve`, {
    method: 'POST',
    body: payload,
    idempotencyKey,
  });
}

export function rejectFxDeal(
  dealId: string,
  payload: DealReasonActionRequest,
  idempotencyKey: string,
): Promise<FxDealDetail> {
  return apiFetch<FxDealDetail>(`/api/v1/fx-deals/${dealId}/reject`, {
    method: 'POST',
    body: payload,
    idempotencyKey,
  });
}

export function cancelFxDeal(
  dealId: string,
  payload: DealReasonActionRequest,
  idempotencyKey: string,
): Promise<FxDealDetail> {
  return apiFetch<FxDealDetail>(`/api/v1/fx-deals/${dealId}/cancel`, {
    method: 'POST',
    body: payload,
    idempotencyKey,
  });
}
