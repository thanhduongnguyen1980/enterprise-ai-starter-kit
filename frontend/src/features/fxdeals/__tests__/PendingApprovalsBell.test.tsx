import { FluentProvider, webLightTheme } from '@fluentui/react-components';
import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { setInMemoryAccessToken } from '../../../api/client';
import { notifyFxDealsUpdated } from '../api/usePendingApprovals';
import { PendingApprovalsBell } from '../components/PendingApprovalsBell';
import type { PendingApprovalSummary } from '../types';

function renderBell(props: {
  enabled: boolean;
  onNavigatePendingQueue?: () => void;
  pollIntervalMs?: number;
}) {
  return render(
    <FluentProvider theme={webLightTheme}>
      <PendingApprovalsBell
        enabled={props.enabled}
        onNavigatePendingQueue={props.onNavigatePendingQueue ?? vi.fn()}
        pollIntervalMs={props.pollIntervalMs ?? 60_000}
      />
    </FluentProvider>,
  );
}

function makeSummary(pendingCount: number, itemCount = 1): PendingApprovalSummary {
  return {
    pendingCount,
    items: Array.from({ length: itemCount }, (_, idx) => ({
      dealId: `90000000-0000-4000-8000-00000000000${idx + 1}`,
      dealRef: `FXS-20261220-00000${idx + 1}`,
      productType: 'FX_SPOT',
      version: 1,
      tradeStatus: 'PENDING_APPROVAL',
      approvalMode: 'MAKER_CHECKER',
      limitCheckStatus: 'RESERVED',
      settlementStatus: 'NOT_INITIATED',
      accountingStatus: 'NOT_GENERATED',
      deskCode: 'FX_HCM',
      bookCode: 'HCM_SPOT_01',
      counterpartyCode: 'CPTY_VCB',
      currencyPair: 'USD/VND',
      direction: 'BUY',
      baseCurrency: 'USD',
      quoteCurrency: 'VND',
      baseAmount: '250000.00',
      dealRate: '25400.000000',
      quoteAmount: '6350000000',
      tradeDate: '2026-12-20',
      valueDate: '2026-12-22',
      createdBy: '30000000-0000-4000-8000-000000000001',
      createdAtUtc: '2026-12-20T03:00:00Z',
    })),
  };
}

describe('PendingApprovalsBell', () => {
  afterEach(() => {
    vi.restoreAllMocks();
    setInMemoryAccessToken(null);
  });

  it('renders nothing and makes no API call when disabled', () => {
    const fetchSpy = vi.spyOn(globalThis, 'fetch');
    renderBell({ enabled: false });
    expect(screen.queryByRole('button')).not.toBeInTheDocument();
    expect(fetchSpy).not.toHaveBeenCalled();
  });

  it('renders 99+ overflow badge, opens preview popover, and navigates on click', async () => {
    setInMemoryAccessToken('test-token');
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockImplementation(() =>
      Promise.resolve(
        new Response(JSON.stringify(makeSummary(120, 2)), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        }),
      ),
    );

    const onNavigate = vi.fn();
    renderBell({ enabled: true, onNavigatePendingQueue: onNavigate });

    const bellButton = await screen.findByRole('button', {
      name: /Pending approvals \(99\+ awaiting review\)/i,
    });
    expect(bellButton).toBeInTheDocument();
    expect(fetchSpy).toHaveBeenCalledWith(
      '/api/v1/fx-deals/pending-approvals?limit=5',
      expect.anything(),
    );

    fireEvent.click(bellButton);
    expect(await screen.findByText('FXS-20261220-000001')).toBeInTheDocument();
    expect(screen.getByText('Showing 2 of 99+')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /View pending queue/i }));
    expect(onNavigate).toHaveBeenCalledTimes(1);
  });

  it('renders empty state cleanly without badge when count is 0', async () => {
    setInMemoryAccessToken('test-token');
    vi.spyOn(globalThis, 'fetch').mockImplementation(() =>
      Promise.resolve(
        new Response(JSON.stringify(makeSummary(0, 0)), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        }),
      ),
    );

    renderBell({ enabled: true });
    const bellButton = await screen.findByRole('button', {
      name: /Pending approvals \(none awaiting review\)/i,
    });
    fireEvent.click(bellButton);
    expect(
      await screen.findByText(/No pending approvals waiting for your 4-eyes review/i),
    ).toBeInTheDocument();
  });

  it('renders loading state, error banner with retry, and refreshes on deals-updated event', async () => {
    setInMemoryAccessToken('test-token');
    let resolveFirst: (value: Response) => void = () => {};
    let callCount = 0;

    vi.spyOn(globalThis, 'fetch').mockImplementation(() => {
      callCount += 1;
      if (callCount === 1) {
        return new Promise<Response>((resolve) => {
          resolveFirst = resolve;
        });
      }
      if (callCount === 2) {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              title: 'Forbidden',
              status: 500,
              detail: 'Temporary server error',
              errorCode: 'INTERNAL_ERROR',
            }),
            { status: 500, headers: { 'Content-Type': 'application/problem+json' } },
          ),
        );
      }
      return Promise.resolve(
        new Response(JSON.stringify(makeSummary(4, 1)), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        }),
      );
    });

    renderBell({ enabled: true });
    const bellButton = screen.getByRole('button', { name: /Pending approvals/i });
    fireEvent.click(bellButton);

    expect(await screen.findByRole('status')).toHaveTextContent(/Loading pending approvals/i);

    await act(async () => {
      resolveFirst(
        new Response(JSON.stringify(makeSummary(1, 1)), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        }),
      );
    });
    expect(await screen.findByText('FXS-20261220-000001')).toBeInTheDocument();

    // Trigger invalidation event -> returns 500 -> shows error banner inside popover
    await act(async () => {
      notifyFxDealsUpdated();
    });
    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent(/Temporary server error/i);
    });

    // Retry recovers -> shows 4 pending approvals
    fireEvent.click(screen.getByRole('button', { name: 'Retry' }));
    expect(
      await screen.findByRole('button', { name: /Pending approvals \(4 awaiting review\)/i }),
    ).toBeInTheDocument();
  });
});
