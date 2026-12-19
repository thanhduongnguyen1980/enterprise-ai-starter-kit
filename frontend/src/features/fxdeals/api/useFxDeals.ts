import { useCallback, useEffect, useState } from 'react';
import { toProblemDetail, type ProblemDetailPayload } from '../../../lib/problemDetailMapper';
import {
  listBooks,
  listCounterparties,
  listCurrencyPairs,
} from '../../referencedata/api/referenceDataApi';
import type { BookItem, CounterpartyItem, CurrencyPairItem } from '../../referencedata/types';
import type { FxDealPage, TradeLifecycleStatus } from '../types';
import { listFxDeals } from './fxDealsApi';

export interface FxBlotterFilters {
  status: TradeLifecycleStatus | 'ALL';
  currencyPair: string;
  bookId: string;
  page: number;
}

export interface UseFxDealsOptions {
  initialStatus?: TradeLifecycleStatus | 'ALL';
}

export function useFxDeals(options: UseFxDealsOptions = {}) {
  const initialStatus = options.initialStatus ?? 'ALL';
  const [filters, setFilters] = useState<FxBlotterFilters>({
    status: initialStatus,
    currencyPair: 'ALL',
    bookId: 'ALL',
    page: 0,
  });
  const [dealsPage, setDealsPage] = useState<FxDealPage>({
    items: [],
    page: 0,
    size: 20,
    totalElements: 0,
    totalPages: 0,
  });
  const [books, setBooks] = useState<BookItem[]>([]);
  const [currencyPairs, setCurrencyPairs] = useState<CurrencyPairItem[]>([]);
  const [counterparties, setCounterparties] = useState<CounterpartyItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [refLoading, setRefLoading] = useState(true);
  const [error, setError] = useState<ProblemDetailPayload | null>(null);

  const loadReferenceLookups = useCallback(async () => {
    setRefLoading(true);
    try {
      const [bookList, pairList, cptyPage] = await Promise.all([
        listBooks(),
        listCurrencyPairs(),
        listCounterparties({ page: 0, size: 100 }),
      ]);
      setBooks(bookList);
      setCurrencyPairs(pairList);
      setCounterparties(cptyPage.items);
    } catch (err) {
      // Non-fatal for blotter table; surface the normalized error if none is currently displayed.
      setError((prev) =>
        prev ??
        toProblemDetail(
          err,
          'Reference Data Lookup Warning',
          'Could not load reference data lookups for deal capture.',
          '/api/v1/reference-data',
        ),
      );
    } finally {
      setRefLoading(false);
    }
  }, []);

  const loadDeals = useCallback(async (activeFilters: FxBlotterFilters) => {
    setLoading(true);
    setError(null);
    try {
      const data = await listFxDeals({
        status: activeFilters.status === 'ALL' ? undefined : activeFilters.status,
        currencyPair: activeFilters.currencyPair === 'ALL' ? undefined : activeFilters.currencyPair,
        bookId: activeFilters.bookId === 'ALL' ? undefined : activeFilters.bookId,
        page: activeFilters.page,
        size: 20,
      });
      setDealsPage(data);
    } catch (err) {
      setError(
        toProblemDetail(
          err,
          'Failed to Load FX Spot Blotter',
          'Could not retrieve FX Spot deals from the server.',
          '/api/v1/fx-deals',
        ),
      );
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadReferenceLookups();
  }, [loadReferenceLookups]);

  useEffect(() => {
    void loadDeals(filters);
  }, [filters, loadDeals]);

  useEffect(() => {
    if (options.initialStatus === undefined) {
      return;
    }
    setFilters((prev) =>
      prev.status === options.initialStatus
        ? prev
        : { ...prev, status: options.initialStatus ?? 'ALL', page: 0 },
    );
  }, [options.initialStatus]);

  const updateFilters = useCallback((patch: Partial<FxBlotterFilters>) => {
    setFilters((prev) => ({
      ...prev,
      ...patch,
      page: patch.page !== undefined ? patch.page : 0,
    }));
  }, []);

  const reload = useCallback(async () => {
    await Promise.all([loadDeals(filters), loadReferenceLookups()]);
  }, [filters, loadDeals, loadReferenceLookups]);

  return {
    filters,
    dealsPage,
    books,
    currencyPairs,
    counterparties,
    loading,
    refLoading,
    error,
    setError,
    updateFilters,
    reload,
  };
}
