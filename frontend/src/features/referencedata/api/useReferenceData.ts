import { useCallback, useEffect, useState } from 'react';
import { toProblemDetail, type ProblemDetailPayload } from '../../../lib/problemDetailMapper';
import type {
  BookItem,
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

export function useReferenceData() {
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

  const loadCoreData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [ccyList, pairList, bookList, holidayList, cptyData] = await Promise.all([
        listCurrencies(),
        listCurrencyPairs(),
        listBooks(),
        listHolidays(),
        listCounterparties({ query: cptyQuery, page: cptyPageIndex, size: 20 }),
      ]);
      setCurrencies(ccyList);
      setCurrencyPairs(pairList);
      setBooks(bookList);
      setHolidays(holidayList);
      setCounterpartiesPage(cptyData);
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
      setLoading(false);
    }
  }, [cptyQuery, cptyPageIndex]);

  useEffect(() => {
    void loadCoreData();
  }, [loadCoreData]);

  const searchCounterparties = useCallback(async (query: string, page = 0) => {
    setCptyQuery(query);
    setCptyPageIndex(page);
    setCptyLoading(true);
    setError(null);
    try {
      const data = await listCounterparties({ query, page, size: 20 });
      setCounterpartiesPage(data);
    } catch (err) {
      setError(
        toProblemDetail(
          err,
          'Failed to Search Counterparties',
          'Could not load counterparties.',
          '/api/v1/reference-data/counterparties',
        ),
      );
    } finally {
      setCptyLoading(false);
    }
  }, []);

  const replaceBook = useCallback((updated: BookItem) => {
    setBooks((prev) => prev.map((book) => (book.bookId === updated.bookId ? updated : book)));
  }, []);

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
    reload: loadCoreData,
    searchCounterparties,
    replaceBook,
  };
}
