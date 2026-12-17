import { apiFetch } from '../../../api/client';
import type {
  BookItem,
  CounterpartyItem,
  CounterpartyPage,
  CreateCounterpartyRequest,
  CreateCurrencyPairRequest,
  CreateCurrencyRequest,
  CreateHolidayRequest,
  CurrencyItem,
  CurrencyPairItem,
  HolidayItem,
  SpotDateResult,
  UpdateBookStpConfigRequest,
  UpdateCounterpartyRequest,
  UpdateCurrencyPairRequest,
  UpdateCurrencyRequest,
  UpdateHolidayRequest,
} from '../types';

export function listCurrencies(
  includeInactive = false,
  signal?: AbortSignal,
): Promise<CurrencyItem[]> {
  const qs = includeInactive ? '?includeInactive=true' : '';
  return apiFetch<CurrencyItem[]>(`/api/v1/reference-data/currencies${qs}`, { signal });
}

export function createCurrency(payload: CreateCurrencyRequest): Promise<CurrencyItem> {
  return apiFetch<CurrencyItem>('/api/v1/reference-data/currencies', {
    method: 'POST',
    body: payload,
  });
}

export function updateCurrency(
  code: string,
  payload: UpdateCurrencyRequest,
): Promise<CurrencyItem> {
  return apiFetch<CurrencyItem>(`/api/v1/reference-data/currencies/${encodeURIComponent(code)}`, {
    method: 'PATCH',
    body: payload,
  });
}

export function listCurrencyPairs(
  includeInactive = false,
  signal?: AbortSignal,
): Promise<CurrencyPairItem[]> {
  const qs = includeInactive ? '?includeInactive=true' : '';
  return apiFetch<CurrencyPairItem[]>(`/api/v1/reference-data/currency-pairs${qs}`, { signal });
}

export function createCurrencyPair(payload: CreateCurrencyPairRequest): Promise<CurrencyPairItem> {
  return apiFetch<CurrencyPairItem>('/api/v1/reference-data/currency-pairs', {
    method: 'POST',
    body: payload,
  });
}

export function updateCurrencyPair(
  pairId: string,
  payload: UpdateCurrencyPairRequest,
): Promise<CurrencyPairItem> {
  return apiFetch<CurrencyPairItem>(`/api/v1/reference-data/currency-pairs/${pairId}`, {
    method: 'PATCH',
    body: payload,
  });
}

export function listBooks(signal?: AbortSignal): Promise<BookItem[]> {
  return apiFetch<BookItem[]>('/api/v1/reference-data/books', { signal });
}

export function updateBookStpConfig(
  bookId: string,
  payload: UpdateBookStpConfigRequest,
): Promise<BookItem> {
  return apiFetch<BookItem>(`/api/v1/reference-data/books/${bookId}/stp-config`, {
    method: 'PATCH',
    body: payload,
  });
}

export function listCounterparties(
  params: { query?: string; page?: number; size?: number; includeInactive?: boolean } = {},
  signal?: AbortSignal,
): Promise<CounterpartyPage> {
  const search = new URLSearchParams();
  if (params.query && params.query.trim().length > 0) {
    search.set('query', params.query.trim());
  }
  if (params.includeInactive) {
    search.set('includeInactive', 'true');
  }
  search.set('page', String(params.page ?? 0));
  search.set('size', String(params.size ?? 20));
  return apiFetch<CounterpartyPage>(`/api/v1/reference-data/counterparties?${search.toString()}`, {
    signal,
  });
}

export function createCounterparty(
  payload: CreateCounterpartyRequest,
): Promise<CounterpartyItem> {
  return apiFetch<CounterpartyItem>('/api/v1/reference-data/counterparties', {
    method: 'POST',
    body: payload,
  });
}

export function updateCounterparty(
  counterpartyId: string,
  payload: UpdateCounterpartyRequest,
): Promise<CounterpartyItem> {
  return apiFetch<CounterpartyItem>(`/api/v1/reference-data/counterparties/${counterpartyId}`, {
    method: 'PATCH',
    body: payload,
  });
}

export function listHolidays(
  params: { currencyCode?: string; year?: number; includeInactive?: boolean } = {},
  signal?: AbortSignal,
): Promise<HolidayItem[]> {
  const search = new URLSearchParams();
  if (params.currencyCode && params.currencyCode !== 'ALL') {
    search.set('currencyCode', params.currencyCode);
  }
  if (typeof params.year === 'number') {
    search.set('year', String(params.year));
  }
  if (params.includeInactive) {
    search.set('includeInactive', 'true');
  }
  const qs = search.toString();
  return apiFetch<HolidayItem[]>(
    qs ? `/api/v1/reference-data/holidays?${qs}` : '/api/v1/reference-data/holidays',
    { signal },
  );
}

export function createHoliday(payload: CreateHolidayRequest): Promise<HolidayItem> {
  return apiFetch<HolidayItem>('/api/v1/reference-data/holidays', {
    method: 'POST',
    body: payload,
  });
}

export function updateHoliday(
  holidayId: string,
  payload: UpdateHolidayRequest,
): Promise<HolidayItem> {
  return apiFetch<HolidayItem>(`/api/v1/reference-data/holidays/${holidayId}`, {
    method: 'PATCH',
    body: payload,
  });
}

export function calculateSpotDate(
  currencyPair: string,
  tradeDate?: string,
  signal?: AbortSignal,
): Promise<SpotDateResult> {
  const search = new URLSearchParams({ currencyPair });
  if (tradeDate && tradeDate.trim().length > 0) {
    search.set('tradeDate', tradeDate.trim());
  }
  return apiFetch<SpotDateResult>(`/api/v1/reference-data/spot-date?${search.toString()}`, {
    signal,
  });
}
