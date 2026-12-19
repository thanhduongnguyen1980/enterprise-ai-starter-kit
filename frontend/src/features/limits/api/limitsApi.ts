import { apiFetch } from '../../../api/client';
import type {
  CounterpartyLimitItem,
  CounterpartyLimitPage,
  CreateCounterpartyLimitRequest,
  LimitBreachEventPage,
  LimitBreachType,
  LimitStatus,
  LimitUtilizationPage,
  LimitUtilizationStatus,
  UpdateCounterpartyLimitRequest,
} from '../types';

export interface ListLimitsParams {
  counterpartyId?: string;
  status?: LimitStatus | '';
  tier?: number | '';
  page?: number;
  size?: number;
}

export interface ListUtilizationsParams {
  counterpartyId?: string;
  status?: LimitUtilizationStatus | '';
  page?: number;
  size?: number;
}

export interface ListBreachEventsParams {
  counterpartyId?: string;
  breachType?: LimitBreachType | '';
  page?: number;
  size?: number;
}

function buildQuery(params: Record<string, string | number | undefined>): string {
  const sp = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== '') {
      sp.set(key, String(value));
    }
  });
  const qs = sp.toString();
  return qs ? `?${qs}` : '';
}

export async function listCounterpartyLimits(
  params: ListLimitsParams = {},
): Promise<CounterpartyLimitPage> {
  const query = buildQuery({
    counterpartyId: params.counterpartyId,
    status: params.status,
    tier: params.tier,
    page: params.page ?? 0,
    size: params.size ?? 20,
  });
  return apiFetch<CounterpartyLimitPage>(`/api/v1/limits${query}`);
}

export async function createCounterpartyLimit(
  payload: CreateCounterpartyLimitRequest,
): Promise<CounterpartyLimitItem> {
  return apiFetch<CounterpartyLimitItem>('/api/v1/limits', {
    method: 'POST',
    body: payload,
  });
}

export async function updateCounterpartyLimit(
  limitId: string,
  payload: UpdateCounterpartyLimitRequest,
): Promise<CounterpartyLimitItem> {
  return apiFetch<CounterpartyLimitItem>(`/api/v1/limits/${encodeURIComponent(limitId)}`, {
    method: 'PATCH',
    body: payload,
  });
}

export async function listLimitUtilizations(
  params: ListUtilizationsParams = {},
): Promise<LimitUtilizationPage> {
  const query = buildQuery({
    counterpartyId: params.counterpartyId,
    status: params.status,
    page: params.page ?? 0,
    size: params.size ?? 20,
  });
  return apiFetch<LimitUtilizationPage>(`/api/v1/limits/utilizations${query}`);
}

export async function listLimitBreachEvents(
  params: ListBreachEventsParams = {},
): Promise<LimitBreachEventPage> {
  const query = buildQuery({
    counterpartyId: params.counterpartyId,
    breachType: params.breachType,
    page: params.page ?? 0,
    size: params.size ?? 20,
  });
  return apiFetch<LimitBreachEventPage>(`/api/v1/limits/breach-events${query}`);
}
