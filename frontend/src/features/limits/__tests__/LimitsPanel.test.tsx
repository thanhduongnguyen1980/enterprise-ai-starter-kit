import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { setInMemoryAccessToken } from '../../../api/client';
import { AuthProvider } from '../../auth/context/AuthProvider';
import type { UserProfile } from '../../auth/types';
import { LimitsPanel } from '../components/LimitsPanel';

const RISK_USER: UserProfile = {
  userId: '30000000-0000-4000-8000-000000000010',
  username: 'risk_mo01',
  fullName: 'Risk Officer',
  roles: ['MO_RISK'],
  authorities: ['LIMIT_READ', 'LIMIT_UPDATE', 'REF_DATA_READ'],
  desks: [],
  mustChangePassword: false,
};

const AUDITOR_USER: UserProfile = {
  userId: '30000000-0000-4000-8000-000000000011',
  username: 'auditor01',
  fullName: 'Auditor User',
  roles: ['AUDITOR'],
  authorities: ['LIMIT_READ', 'AUDIT_READ'],
  desks: [],
  mustChangePassword: false,
};

const LIMITS_PAGE = {
  items: [
    {
      limitId: '90000000-0000-4000-8000-000000000001',
      counterpartyId: '70000000-0000-4000-8000-000000000001',
      counterpartyCode: 'CPTY_VCB',
      counterpartyLegalName: 'Vietcombank',
      tier: 4,
      limitCurrency: 'VND',
      limitAmountVnd: '50000000000.0000',
      warningThresholdPct: '80.00',
      status: 'ACTIVE',
      reservedAmountVnd: '1000000000.0000',
      consumedAmountVnd: '500000000.0000',
      availableAmountVnd: '48500000000.0000',
      utilizationPct: '3.00',
      version: 1,
      createdAtUtc: '2026-12-19T01:00:00Z',
      updatedAtUtc: '2026-12-19T02:00:00Z',
    },
  ],
  page: 0,
  size: 20,
  totalElements: 1,
  totalPages: 1,
};

const BREACHES_PAGE = {
  items: [
    {
      breachId: 'b0000000-0000-4000-8000-000000000001',
      counterpartyId: '70000000-0000-4000-8000-000000000001',
      counterpartyCode: 'CPTY_VCB',
      counterpartyLegalName: 'Vietcombank',
      dealId: 'd0000000-0000-4000-8000-000000000001',
      breachType: 'WARNING',
      requestedAmountVnd: '42000000000.0000',
      availableLimitVnd: '50000000000.0000',
      currentUtilizationVnd: '0.0000',
      limitAmountVnd: '50000000000.0000',
      overrideUserId: null,
      overrideReason: null,
      occurredAtUtc: '2026-12-19T03:00:00Z',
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

function mockFetchForLimits() {
  vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
    const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;
    if (url.includes('/api/v1/limits/breach-events')) return jsonResponse(BREACHES_PAGE);
    if (url.includes('/api/v1/limits/utilizations')) {
      return jsonResponse({ items: [], page: 0, size: 20, totalElements: 0, totalPages: 0 });
    }
    if (url.includes('/api/v1/limits')) return jsonResponse(LIMITS_PAGE);
    if (url.includes('/api/v1/reference-data/counterparties')) {
      return jsonResponse({
        items: [
          {
            counterpartyId: '70000000-0000-4000-8000-000000000001',
            code: 'CPTY_VCB',
            legalName: 'Vietcombank',
            partyType: 'BANK',
            countryCode: 'VN',
            status: 'ACTIVE',
            version: 0,
          },
        ],
        page: 0,
        size: 100,
        totalElements: 1,
        totalPages: 1,
      });
    }
    return jsonResponse({}, 404);
  });
}

function renderWithUser(user: UserProfile) {
  setInMemoryAccessToken('test.jwt');
  return render(
    <AuthProvider initialUser={user}>
      <LimitsPanel />
    </AuthProvider>,
  );
}

describe('LimitsPanel', () => {
  afterEach(() => {
    setInMemoryAccessToken(null);
    vi.restoreAllMocks();
  });

  it('shows configured limits and edit/create controls for LIMIT_UPDATE users', async () => {
    mockFetchForLimits();
    renderWithUser(RISK_USER);

    expect(await screen.findByText('CPTY_VCB')).toBeInTheDocument();
    expect(screen.getByText('50,000,000,000.0000')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /New Credit Limit/i })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /^Edit$/i })).toBeInTheDocument();

    fireEvent.click(screen.getByRole('tab', { name: /Breach Events/i }));
    await waitFor(() => {
      expect(screen.getByText('WARNING')).toBeInTheDocument();
    });
  });

  it('hides mutation actions for read-only AUDITOR holding LIMIT_READ only', async () => {
    mockFetchForLimits();
    renderWithUser(AUDITOR_USER);

    expect(await screen.findByText('CPTY_VCB')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /New Credit Limit/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /^Edit$/i })).not.toBeInTheDocument();
  });
});
