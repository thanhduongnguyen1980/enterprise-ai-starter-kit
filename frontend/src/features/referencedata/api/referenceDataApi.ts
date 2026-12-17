import { apiFetch } from '../../../api/client';
import type {
  BookItem,
  CounterpartyPage,
  CurrencyItem,
  CurrencyPairItem,
  HolidayItem,
  SpotDateResult,
  UpdateBookStpConfigRequest,
} from '../types';

export function listCurrencies(signal?: AbortSignal): Promise<CurrencyItem[]> {
  return apiFetch<CurrencyItem[]>('/api/v1/reference-data/currencies', { signal });
}

export function listCurrencyPairs(signal?: AbortSignal): Promise<CurrencyPairItem[]> {
  return apiFetch<CurrencyPairItem[]>('/api/v1/reference-data/currency-pairs', { signal });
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
  params: { query?: string; page?: number; size?: number } = {},
  signal?: AbortSignal,
): Promise<CounterpartyPage> {
  const search = new URLSearchParams();
  if (params.query && params.query.trim().length > 0) {
    search.set('query', params.query.trim());
  }
  search.set('page', String(params.page ?? 0));
  search.set('size', String(params.size ?? 20));
  return apiFetch<CounterpartyPage>(`/api/v1/reference-data/counterparties?${search.toString()}`, {
    signal,
  });
}

export function listHolidays(
  params: { currencyCode?: string; year?: number } = {},
  signal?: AbortSignal,
): Promise<HolidayItem[]> {
  const search = new URLSearchParams();
  if (params.currencyCode && params.currencyCode !== 'ALL') {
    search.set('currencyCode', params.currencyCode);
  }
  if (typeof params.year === 'number') {
    search.set('year', String(params.year));
  }
  const qs = search.toString();
  return apiFetch<HolidayItem[]>(
    qs ? `/api/v1/reference-data/holidays?${qs}` : '/api/v1/reference-data/holidays',
    { signal },
  );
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
