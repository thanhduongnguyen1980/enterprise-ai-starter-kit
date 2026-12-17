import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { setInMemoryAccessToken } from '../../../api/client';
import { AuthProvider } from '../../auth/context/AuthProvider';
import type { UserProfile } from '../../auth/types';
import { FxDealsPanel } from '../components/FxDealsPanel';

const TRADER_ID = '30000000-0000-4000-8000-000000000001';
const SUPERVISOR_ID = '30000000-0000-4000-8000-000000000003';
const DESK_HCM_ID = '20000000-0000-4000-8000-000000000001';
const BOOK_ID = '60000000-0000-4000-8000-000000000001';
const CPTY_ID = '70000000-0000-4000-8000-000000000001';
const DEAL_ID = '90000000-0000-4000-8000-000000000001';

const TRADER_USER: UserProfile = {
  userId: TRADER_ID,
  username: 'trader_hcm01',
  fullName: 'Trader HCM',
  roles: ['FO_TRADER'],
  authorities: [
    'REF_DATA_READ',
    'FX_DEAL_READ',
    'FX_DEAL_CREATE',
    'FX_DEAL_UPDATE',
    'FX_DEAL_SUBMIT',
    'FX_DEAL_CANCEL',
  ],
  desks: [{ deskId: DESK_HCM_ID, code: 'FX_HCM', name: 'HCM Desk' }],
  mustChangePassword: false,
};

const SUPERVISOR_USER: UserProfile = {
  userId: SUPERVISOR_ID,
  username: 'supervisor_hcm01',
  fullName: 'Supervisor HCM',
  roles: ['FO_SUPERVISOR'],
  authorities: [
    'REF_DATA_READ',
    'FX_DEAL_READ',
    'FX_DEAL_APPROVE',
    'FX_DEAL_CANCEL',
    'FX_DEAL_CANCEL_BOOKED',
  ],
  desks: [{ deskId: DESK_HCM_ID, code: 'FX_HCM', name: 'HCM Desk' }],
  mustChangePassword: false,
};

const BOOKS = [
  {
    bookId: BOOK_ID,
    deskId: DESK_HCM_ID,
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

const COUNTERPARTIES = {
  items: [
    {
      counterpartyId: CPTY_ID,
      code: 'CPTY_VCB',
      legalName: 'Vietcombank Treasury',
      bicCode: 'BFTVVNVX',
      partyType: 'BANK',
      riskRating: 'AA',
      status: 'ACTIVE',
    },
  ],
  page: 0,
  size: 100,
  totalElements: 1,
  totalPages: 1,
};

const DRAFT_DEAL = {
  dealId: DEAL_ID,
  dealRef: 'FXS-20261217-000001',
  productType: 'FX_SPOT',
  version: 0,
  tradeVersion: 1,
  tradeStatus: 'DRAFT',
  approvalMode: 'MAKER_CHECKER',
  limitCheckStatus: 'NOT_CHECKED',
  settlementStatus: 'NOT_INITIATED',
  accountingStatus: 'NOT_GENERATED',
  deskCode: 'FX_HCM',
  bookCode: 'HCM_SPOT_01',
  counterpartyCode: 'CPTY_VCB',
  currencyPair: 'USD/VND',
  direction: 'BUY',
  baseCurrency: 'USD',
  quoteCurrency: 'VND',
  baseAmount: '1000000.00',
  dealRate: '25400.000000',
  quoteAmount: '25400000000',
  marketReferenceRate: '25400.000000',
  tradeDate: '2026-12-17',
  valueDate: '2026-12-21',
  remarks: null,
  createdBy: TRADER_ID,
  createdAtUtc: '2026-12-17T03:00:00Z',
  submittedAtUtc: null,
  approvedBy: null,
  approvedAtUtc: null,
  rejectedBy: null,
  rejectionReason: null,
  cancelledBy: null,
  cancellationReason: null,
  legs: [
    {
      legNumber: 1,
      legRole: 'BASE',
      payReceive: 'RECEIVE',
      currency: 'USD',
      amount: '1000000.00',
      valueDate: '2026-12-21',
    },
    {
      legNumber: 2,
      legRole: 'QUOTE',
      payReceive: 'PAY',
      currency: 'VND',
      amount: '25400000000',
      valueDate: '2026-12-21',
    },
  ],
  contractualCashflows: [],
  tradeEvents: [
    {
      eventId: 'e1',
      tradeVersion: 1,
      eventType: 'DEAL_CREATED',
      fromStatus: null,
      toStatus: 'DRAFT',
      actorId: TRADER_ID,
      reason: null,
      traceId: 'trace-01',
      occurredAtUtc: '2026-12-17T03:00:00Z',
    },
  ],
};

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'content-type': 'application/json' },
  });
}

describe('FxDealsPanel', () => {
  afterEach(() => {
    setInMemoryAccessToken(null);
    vi.restoreAllMocks();
  });

  it('allows FO_TRADER to capture a draft deal with Idempotency-Key and submit it for 4-eyes approval', async () => {
    setInMemoryAccessToken('trader.jwt');
    let capturedIdempotencyHeader: string | null = null;
    let currentDeal = DRAFT_DEAL;

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;
      const method = init?.method ?? 'GET';

      if (url.endsWith('/api/v1/reference-data/books')) return jsonResponse(BOOKS);
      if (url.endsWith('/api/v1/reference-data/currency-pairs')) return jsonResponse(PAIRS);
      if (url.includes('/api/v1/reference-data/counterparties')) return jsonResponse(COUNTERPARTIES);
      if (url.includes('/api/v1/reference-data/spot-date')) {
        return jsonResponse({
          currencyPair: 'USD/VND',
          tradeDate: '2026-12-17',
          spotValueDate: '2026-12-21',
          spotLagDays: 2,
          rollConvention: 'FOLLOWING',
        });
      }
      if (url.startsWith('/api/v1/fx-deals?') && method === 'GET') {
        return jsonResponse({
          items: [currentDeal],
          page: 0,
          size: 20,
          totalElements: 1,
          totalPages: 1,
        });
      }
      if (url === '/api/v1/fx-deals' && method === 'POST') {
        const headers = new Headers(init?.headers);
        capturedIdempotencyHeader = headers.get('Idempotency-Key');
        return jsonResponse(DRAFT_DEAL, 201);
      }
      if (url === `/api/v1/fx-deals/${DEAL_ID}` && method === 'GET') {
        return jsonResponse(currentDeal);
      }
      if (url === `/api/v1/fx-deals/${DEAL_ID}/submit` && method === 'POST') {
        currentDeal = {
          ...DRAFT_DEAL,
          version: 1,
          tradeStatus: 'PENDING_APPROVAL',
          limitCheckStatus: 'SKIPPED_MVP',
        };
        return jsonResponse(currentDeal, 200);
      }
      return jsonResponse({}, 404);
    });

    render(
      <AuthProvider initialUser={TRADER_USER} skipInitialRefresh>
        <FxDealsPanel />
      </AuthProvider>,
    );

    expect(await screen.findByText('FXS-20261217-000001')).toBeInTheDocument();

    // Open capture modal and submit a draft
    fireEvent.click(screen.getByRole('button', { name: 'Capture Spot Deal' }));
    await waitFor(() => {
      expect(screen.getByLabelText('Value Date (YYYY-MM-DD)')).toHaveValue('2026-12-21');
    });
    fireEvent.change(screen.getByLabelText('Base Amount (USD)'), {
      target: { value: '1000000.00' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Capture Draft Deal' }));

    await waitFor(() => {
      expect(screen.getByText(/FX Spot deal FXS-20261217-000001 captured/i)).toBeInTheDocument();
    });
    expect(capturedIdempotencyHeader).toBeTruthy();

    // Inspector drawer auto-opened for the created draft; click Submit Deal
    fireEvent.click(await screen.findByRole('button', { name: 'Submit Deal' }));
    await waitFor(() => {
      expect(screen.getByText(/submitted for 4-eyes approval/i)).toBeInTheDocument();
    });
  });

  it('allows FO_SUPERVISOR to approve a PENDING_APPROVAL deal and view 2 generated cashflows', async () => {
    setInMemoryAccessToken('supervisor.jwt');
    const pendingDeal = {
      ...DRAFT_DEAL,
      version: 1,
      tradeStatus: 'PENDING_APPROVAL',
      limitCheckStatus: 'SKIPPED_MVP',
    };
    const bookedDeal = {
      ...pendingDeal,
      version: 2,
      tradeStatus: 'BOOKED',
      approvedBy: SUPERVISOR_ID,
      contractualCashflows: [
        {
          cashflowId: 'cf-1',
          direction: 'RECEIVE',
          currency: 'USD',
          amount: '1000000.00',
          valueDate: '2026-12-21',
          status: 'SCHEDULED',
        },
        {
          cashflowId: 'cf-2',
          direction: 'PAY',
          currency: 'VND',
          amount: '25400000000',
          valueDate: '2026-12-21',
          status: 'SCHEDULED',
        },
      ],
    };

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;
      const method = init?.method ?? 'GET';

      if (url.endsWith('/api/v1/reference-data/books')) return jsonResponse(BOOKS);
      if (url.endsWith('/api/v1/reference-data/currency-pairs')) return jsonResponse(PAIRS);
      if (url.includes('/api/v1/reference-data/counterparties')) return jsonResponse(COUNTERPARTIES);
      if (url.startsWith('/api/v1/fx-deals?') && method === 'GET') {
        return jsonResponse({
          items: [pendingDeal],
          page: 0,
          size: 20,
          totalElements: 1,
          totalPages: 1,
        });
      }
      if (url === `/api/v1/fx-deals/${DEAL_ID}` && method === 'GET') {
        return jsonResponse(pendingDeal);
      }
      if (url === `/api/v1/fx-deals/${DEAL_ID}/approve` && method === 'POST') {
        return jsonResponse(bookedDeal);
      }
      return jsonResponse({}, 404);
    });

    render(
      <AuthProvider initialUser={SUPERVISOR_USER} skipInitialRefresh>
        <FxDealsPanel />
      </AuthProvider>,
    );

    // Supervisor does not have FX_DEAL_CREATE
    expect(await screen.findByText('FXS-20261217-000001')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Capture Spot Deal' })).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Inspect' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Approve (4-Eyes)' }));

    await waitFor(() => {
      expect(screen.getByText(/approved and BOOKED \(2 cashflows generated\)/i)).toBeInTheDocument();
    });
    expect(screen.getAllByText('SCHEDULED')).toHaveLength(2);
  });

  it('renders empty and network error states cleanly', async () => {
    setInMemoryAccessToken('trader.jwt');

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;
      if (url.endsWith('/api/v1/reference-data/books')) return jsonResponse([]);
      if (url.endsWith('/api/v1/reference-data/currency-pairs')) return jsonResponse([]);
      if (url.includes('/api/v1/reference-data/counterparties')) {
        return jsonResponse({ items: [], page: 0, size: 100, totalElements: 0, totalPages: 0 });
      }
      if (url.startsWith('/api/v1/fx-deals?')) {
        return jsonResponse({ items: [], page: 0, size: 20, totalElements: 0, totalPages: 0 });
      }
      return jsonResponse({}, 404);
    });

    const { unmount } = render(
      <AuthProvider initialUser={TRADER_USER} skipInitialRefresh>
        <FxDealsPanel />
      </AuthProvider>,
    );

    expect(
      await screen.findByText('No FX Spot deals found matching the current filters.'),
    ).toBeInTheDocument();
    unmount();

    vi.spyOn(globalThis, 'fetch').mockRejectedValue(new TypeError('Failed to fetch'));
    render(
      <AuthProvider initialUser={TRADER_USER} skipInitialRefresh>
        <FxDealsPanel />
      </AuthProvider>,
    );

    expect(await screen.findByRole('alert')).toHaveTextContent('NETWORK_ERROR');
  });
});
