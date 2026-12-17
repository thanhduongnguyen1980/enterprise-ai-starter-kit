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

const BO_EDITOR_USER: UserProfile = {
  userId: '30000000-0000-4000-8000-000000000007',
  username: 'bo_ops01',
  fullName: 'BO Operator',
  roles: ['BO_OPERATOR'],
  authorities: ['REF_DATA_READ', 'REF_DATA_CREATE', 'REF_DATA_UPDATE', 'FX_DEAL_GLOBAL_READ'],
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
  { code: 'USD', name: 'US Dollar', decimalScale: 2, defaultCalendarCode: 'US', status: 'ACTIVE', version: 0 },
  { code: 'VND', name: 'Vietnamese Dong', decimalScale: 0, defaultCalendarCode: 'VN', status: 'ACTIVE', version: 0 },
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
    version: 0,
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
    status: 'ACTIVE',
    version: 0,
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
      version: 0,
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

  it('allows REF_DATA_CREATE and REF_DATA_UPDATE user to configure Currency Pairs, Counterparties, Currencies, and Holidays without BOOK_STP_UPDATE', async () => {
    setInMemoryAccessToken('bo.jwt');

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;
      const method = init?.method ?? 'GET';

      if (url.includes('/api/v1/reference-data/currencies') && method === 'GET') {
        return jsonResponse(CURRENCIES);
      }
      if (url.includes('/api/v1/reference-data/currency-pairs') && method === 'GET') {
        return jsonResponse(PAIRS);
      }
      if (url.endsWith('/api/v1/reference-data/books') && method === 'GET') {
        return jsonResponse(BOOKS);
      }
      if (url.includes('/api/v1/reference-data/holidays') && method === 'GET') {
        return jsonResponse(HOLIDAYS);
      }
      if (url.includes('/api/v1/reference-data/counterparties') && method === 'GET') {
        return jsonResponse(COUNTERPARTIES_PAGE);
      }
      if (url.endsWith('/api/v1/reference-data/currency-pairs') && method === 'POST') {
        return jsonResponse(
          {
            pairId: '50000000-0000-4000-8000-000000000099',
            symbol: 'USD/VND',
            baseCurrency: 'USD',
            quoteCurrency: 'VND',
            spotLagDays: 1,
            rateScale: 6,
            marketReferenceRate: '25450.000000',
            maxToleranceBps: 150,
            status: 'ACTIVE',
            version: 0,
          },
          201,
        );
      }
      if (
        url.endsWith('/api/v1/reference-data/holidays/80000000-0000-4000-8000-000000000001') &&
        method === 'PATCH'
      ) {
        return jsonResponse({
          ...HOLIDAYS[0],
          status: 'INACTIVE',
          version: 1,
        });
      }
      return jsonResponse({}, 404);
    });

    render(
      <AuthProvider initialUser={BO_EDITOR_USER} skipInitialRefresh>
        <ReferenceDataPanel />
      </AuthProvider>,
    );

    expect(await screen.findByText('HCM_SPOT_01')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Configure STP' })).not.toBeInTheDocument();
    expect(screen.queryByText('Read-Only')).not.toBeInTheDocument();

    // Tab 2: Currency Pairs create
    fireEvent.click(screen.getByRole('tab', { name: /Currency Pairs/i }));
    fireEvent.click(await screen.findByRole('button', { name: 'Add Currency Pair' }));
    fireEvent.change(screen.getByLabelText('Spot Lag (Business Days, 0–5)'), {
      target: { value: '1' },
    });
    fireEvent.change(screen.getByLabelText('Market Reference Rate'), {
      target: { value: '25450.000000' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Create Currency Pair' }));

    await waitFor(() => {
      expect(screen.getByText(/Currency pair USD\/VND saved/i)).toBeInTheDocument();
    });

    // Tab 3: Counterparties Add button visible
    fireEvent.click(screen.getByRole('tab', { name: /Counterparties/i }));
    expect(await screen.findByRole('button', { name: 'Add Counterparty' })).toBeInTheDocument();

    // Tab 4: Currencies & Holidays edit/deactivate
    fireEvent.click(screen.getByRole('tab', { name: /Currencies & Holidays/i }));
    expect(await screen.findByRole('button', { name: 'Add Currency' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Add Holiday' })).toBeInTheDocument();

    const configureButtons = screen.getAllByRole('button', { name: 'Configure' });
    const targetBtn = configureButtons[configureButtons.length - 1];
    expect(targetBtn).toBeDefined();
    if (targetBtn) {
      fireEvent.click(targetBtn);
    }
    fireEvent.click(screen.getByRole('button', { name: 'Save Holiday' }));

    await waitFor(() => {
      expect(screen.getByText(/Holiday VND \(2026-04-30\) saved/i)).toBeInTheDocument();
    });
  });
});
