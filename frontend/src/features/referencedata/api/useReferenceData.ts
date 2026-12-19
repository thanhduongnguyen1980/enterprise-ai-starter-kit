import { useCallback, useEffect, useRef, useState } from 'react';
import { toProblemDetail, type ProblemDetailPayload } from '../../../lib/problemDetailMapper';
import type {
  BookItem,
  CounterpartyItem,
  CounterpartyPage,
  CurrencyItem,
  CurrencyPairItem,
  HolidayItem,
} from '../types';
import {
  listBooks,
  listCounterparties,
  listCurrencies,
  listCurrencyPairs,
  listHolidays,
} from './referenceDataApi';

export interface UseReferenceDataOptions {
  includeInactive?: boolean;
}

export function useReferenceData(options: UseReferenceDataOptions = {}) {
  const includeInactive = options.includeInactive ?? false;
  const [currencies, setCurrencies] = useState<CurrencyItem[]>([]);
  const [currencyPairs, setCurrencyPairs] = useState<CurrencyPairItem[]>([]);
  const [books, setBooks] = useState<BookItem[]>([]);
  const [holidays, setHolidays] = useState<HolidayItem[]>([]);
  const [counterpartiesPage, setCounterpartiesPage] = useState<CounterpartyPage>({
    items: [],
    page: 0,
    size: 20,
    totalElements: 0,
    totalPages: 0,
  });
  const [cptyQuery, setCptyQuery] = useState('');
  const [cptyPageIndex, setCptyPageIndex] = useState(0);
  const [loading, setLoading] = useState(true);
  const [cptyLoading, setCptyLoading] = useState(false);
  const [error, setError] = useState<ProblemDetailPayload | null>(null);

  // Track in-flight core load via ref to avoid stale loading closure and reload loops
  const inFlightCoreLoadRef = useRef(false);

  // Load core reference data (currencies, pairs, books, holidays) once on mount
  const loadCoreData = useCallback(async () => {
    if (inFlightCoreLoadRef.current) return;
    inFlightCoreLoadRef.current = true;

    setLoading(true);
    setError(null);
    try {
      const [ccyList, pairList, bookList, holidayList] = await Promise.all([
        listCurrencies(includeInactive),
        listCurrencyPairs(includeInactive),
        listBooks(),
        listHolidays({ includeInactive }),
      ]);
      setCurrencies(ccyList);
      setCurrencyPairs(pairList);
      setBooks(bookList);
      setHolidays(holidayList);
    } catch (err) {
      setError(
        toProblemDetail(
          err,
          'Failed to Load Reference Data',
          'Could not retrieve reference data from the backend server.',
          '/api/v1/reference-data',
        ),
      );
    } finally {
      inFlightCoreLoadRef.current = false;
      setLoading(false);
    }
  }, [includeInactive]);

  // Load counterparties with pagination - separate from core data
  const loadCounterparties = useCallback(async () => {
    setCptyLoading(true);
    setError(null);
    try {
      const data = await listCounterparties({ query: cptyQuery, page: cptyPageIndex, size: 20, includeInactive });
      setCounterpartiesPage(data);
    } catch (err) {
      setError(
        toProblemDetail(
          err,
          'Failed to Load Counterparties',
          'Could not load counterparties.',
          '/api/v1/reference-data/counterparties',
        ),
      );
    } finally {
      setCptyLoading(false);
    }
  }, [cptyQuery, cptyPageIndex, includeInactive]);

  // Initial load: core data + first counterparties page
  useEffect(() => {
    void loadCoreData();
  }, [loadCoreData]);

  useEffect(() => {
    void loadCounterparties();
  }, [loadCounterparties]);

  const searchCounterparties = useCallback(
    async (query: string, page = 0) => {
      setCptyQuery(query);
      setCptyPageIndex(page);
      // loadCounterparties will be triggered by the useEffect watching cptyQuery/cptyPageIndex
    },
    [],
  );

  const replaceBook = useCallback((updated: BookItem) => {
    setBooks((prev) => prev.map((book) => (book.bookId === updated.bookId ? updated : book)));
  }, []);

  const upsertCurrency = useCallback((saved: CurrencyItem) => {
    setCurrencies((prev) => {
      const exists = prev.some((c) => c.code === saved.code);
      const next = exists
        ? prev.map((c) => (c.code === saved.code ? saved : c))
        : [...prev, saved];
      return [...next].sort((a, b) => a.code.localeCompare(b.code));
    });
  }, []);

  const upsertCurrencyPair = useCallback((saved: CurrencyPairItem) => {
    setCurrencyPairs((prev) => {
      const exists = prev.some((p) => p.pairId === saved.pairId);
      const next = exists
        ? prev.map((p) => (p.pairId === saved.pairId ? saved : p))
        : [...prev, saved];
      return [...next].sort((a, b) => a.symbol.localeCompare(b.symbol));
    });
  }, []);

  const upsertCounterparty = useCallback(
    (saved: CounterpartyItem) => {
      setCounterpartiesPage((prev) => {
        const exists = prev.items.some((c) => c.counterpartyId === saved.counterpartyId);
        if (exists) {
          return {
            ...prev,
            items: prev.items.map((c) => (c.counterpartyId === saved.counterpartyId ? saved : c)),
          };
        }
        const trimmedQuery = cptyQuery.trim().toLowerCase();
        const matchesQuery =
          !trimmedQuery ||
          saved.code.toLowerCase().includes(trimmedQuery) ||
          saved.legalName.toLowerCase().includes(trimmedQuery);
        const shouldPrepend = prev.page === 0 && matchesQuery;
        return {
          ...prev,
          items: shouldPrepend ? [saved, ...prev.items] : prev.items,
          totalElements: matchesQuery ? prev.totalElements + 1 : prev.totalElements,
        };
      });
    },
    [cptyQuery],
  );

  const upsertHoliday = useCallback((saved: HolidayItem) => {
    setHolidays((prev) => {
      const exists = prev.some((h) => h.holidayId === saved.holidayId);
      const next = exists
        ? prev.map((h) => (h.holidayId === saved.holidayId ? saved : h))
        : [...prev, saved];
      return [...next].sort(
        (a, b) =>
          a.holidayDate.localeCompare(b.holidayDate) ||
          a.currencyCode.localeCompare(b.currencyCode),
      );
    });
  }, []);

  const reload = useCallback(async () => {
    await Promise.all([loadCoreData(), searchCounterparties(cptyQuery, counterpartiesPage.page)]);
  }, [loadCoreData, searchCounterparties, cptyQuery, counterpartiesPage.page]);

  return {
    currencies,
    currencyPairs,
    books,
    holidays,
    counterpartiesPage,
    cptyQuery,
    loading,
    cptyLoading,
    error,
    setError,
    reload,
    searchCounterparties,
    replaceBook,
    upsertCurrency,
    upsertCurrencyPair,
    upsertCounterparty,
    upsertHoliday,
  };
}
