import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { setInMemoryAccessToken } from '../../../api/client';
import { AuthProvider } from '../../auth/context/AuthProvider';
import type { UserProfile } from '../../auth/types';
import { ReferenceDataPanel } from '../components/ReferenceDataPanel';

const ADMIN_USER: UserProfile = {
  userId: '30000000-0000-4000-8000-000000000009',
  username: 'admin01',
  fullName: 'Admin User',
  roles: ['SYSTEM_ADMIN'],
  authorities: ['REF_DATA_READ', 'BOOK_STP_UPDATE'],
  desks: [],
  mustChangePassword: false,
};

const TRADER_USER: UserProfile = {
  userId: '30000000-0000-4000-8000-000000000001',
  username: 'trader_hcm01',
  fullName: 'Trader HCM',
  roles: ['FO_TRADER'],
  authorities: ['REF_DATA_READ', 'FX_DEAL_READ'],
  desks: [{ deskId: '20000000-0000-4000-8000-000000000001', code: 'FX_HCM', name: 'HCM Desk' }],
  mustChangePassword: false,
};

const BOOK_ID = '60000000-0000-4000-8000-000000000001';

const CURRENCIES = [
  { code: 'USD', name: 'US Dollar', decimalScale: 2, defaultCalendarCode: 'US', status: 'ACTIVE' },
  { code: 'VND', name: 'Vietnamese Dong', decimalScale: 0, defaultCalendarCode: 'VN', status: 'ACTIVE' },
];

const PAIRS = [
  {
    pairId: '50000000-0000-4000-8000-000000000001',
    symbol: 'USD/VND',
    baseCurrency: 'USD',
    quoteCurrency: 'VND',
    spotLagDays: 2,
    rateScale: 6,
    marketReferenceRate: '25400.000000',
    maxToleranceBps: 200,
    status: 'ACTIVE',
  },
];

const BOOKS = [
  {
    bookId: BOOK_ID,
    deskId: '20000000-0000-4000-8000-000000000001',
    deskCode: 'FX_HCM',
    code: 'HCM_SPOT_01',
    name: 'HCM Interbank Spot',
    baseCurrency: 'VND',
    stpEnabled: false,
    stpMaxAmountVnd: null,
    status: 'ACTIVE',
    version: 0,
  },
];

const HOLIDAYS = [
  {
    holidayId: '80000000-0000-4000-8000-000000000001',
    currencyCode: 'VND',
    calendarCode: 'VN',
    holidayDate: '2026-04-30',
    holidayName: 'Reunification Day',
  },
];

const COUNTERPARTIES_PAGE = {
  items: [
    {
      counterpartyId: '70000000-0000-4000-8000-000000000001',
      code: 'CPTY_VCB',
      legalName: 'Vietcombank Treasury',
      bicCode: 'BFTVVNVX',
      partyType: 'BANK',
      riskRating: 'AA',
      status: 'ACTIVE',
    },
  ],
  page: 0,
  size: 20,
  totalElements: 1,
  totalPages: 1,
};

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'content-type': 'application/json' },
  });
}

describe('ReferenceDataPanel', () => {
  afterEach(() => {
    setInMemoryAccessToken(null);
    vi.restoreAllMocks();
  });

  it('allows BOOK_STP_UPDATE admin to configure Book STP and browse all reference data tabs', async () => {
    setInMemoryAccessToken('admin.jwt');

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;
      const method = init?.method ?? 'GET';

      if (url.endsWith('/api/v1/reference-data/currencies')) return jsonResponse(CURRENCIES);
      if (url.endsWith('/api/v1/reference-data/currency-pairs')) return jsonResponse(PAIRS);
      if (url.endsWith('/api/v1/reference-data/books')) return jsonResponse(BOOKS);
      if (url.endsWith('/api/v1/reference-data/holidays')) return jsonResponse(HOLIDAYS);
      if (url.includes('/api/v1/reference-data/counterparties')) return jsonResponse(COUNTERPARTIES_PAGE);
      if (url.endsWith(`/api/v1/reference-data/books/${BOOK_ID}/stp-config`) && method === 'PATCH') {
        return jsonResponse({
          ...BOOKS[0],
          stpEnabled: true,
          stpMaxAmountVnd: '5000000000',
          version: 1,
        });
      }
      return jsonResponse({}, 404);
    });

    render(
      <AuthProvider initialUser={ADMIN_USER} skipInitialRefresh>
        <ReferenceDataPanel />
      </AuthProvider>,
    );

    expect(await screen.findByText('HCM_SPOT_01')).toBeInTheDocument();

    // Open Book STP Config modal and save
    fireEvent.click(screen.getByRole('button', { name: 'Configure STP' }));
    fireEvent.click(screen.getByRole('checkbox', { name: /Enable Straight-Through Processing/i }));
    fireEvent.change(screen.getByLabelText('STP Max Threshold (VND)'), {
      target: { value: '5000000000' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Save STP Config' }));

    await waitFor(() => {
      expect(screen.getByText(/Book HCM_SPOT_01 STP config saved/i)).toBeInTheDocument();
    });
    expect(screen.getByText('5,000,000,000 VND')).toBeInTheDocument();

    // Switch across Currency Pairs, Counterparties, and Holidays tabs
    fireEvent.click(screen.getByRole('tab', { name: /Currency Pairs/i }));
    expect(await screen.findByText('USD/VND')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('tab', { name: /Counterparties/i }));
    expect(await screen.findByText('CPTY_VCB')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('tab', { name: /Currencies & Holidays/i }));
    expect(await screen.findByText('Reunification Day')).toBeInTheDocument();
  });

  it('hides STP mutation controls for read-only users and renders network errors cleanly', async () => {
    setInMemoryAccessToken('trader.jwt');

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;
      if (url.endsWith('/api/v1/reference-data/currencies')) return jsonResponse(CURRENCIES);
      if (url.endsWith('/api/v1/reference-data/currency-pairs')) return jsonResponse(PAIRS);
      if (url.endsWith('/api/v1/reference-data/books')) return jsonResponse(BOOKS);
      if (url.endsWith('/api/v1/reference-data/holidays')) return jsonResponse(HOLIDAYS);
      if (url.includes('/api/v1/reference-data/counterparties')) return jsonResponse(COUNTERPARTIES_PAGE);
      return jsonResponse({}, 404);
    });

    const { unmount } = render(
      <AuthProvider initialUser={TRADER_USER} skipInitialRefresh>
        <ReferenceDataPanel />
      </AuthProvider>,
    );

    expect(await screen.findByText('Read-Only')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Configure STP' })).not.toBeInTheDocument();
    unmount();

    vi.spyOn(globalThis, 'fetch').mockRejectedValue(new TypeError('Failed to fetch'));
    render(
      <AuthProvider initialUser={TRADER_USER} skipInitialRefresh>
        <ReferenceDataPanel />
      </AuthProvider>,
    );

    expect(await screen.findByRole('alert')).toHaveTextContent('NETWORK_ERROR');
  });
});
