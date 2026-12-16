import { render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { setInMemoryAccessToken } from '../../../api/client';
import { AuditEventsTable } from '../components/AuditEventsTable';

describe('AuditEventsTable', () => {
  afterEach(() => {
    setInMemoryAccessToken(null);
    vi.restoreAllMocks();
  });

  it('renders paginated audit events from /api/v1/audit-events', async () => {
    setInMemoryAccessToken('audit.jwt.token');
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(
      new Response(
        JSON.stringify({
          items: [
            {
              eventId: '50000000-0000-4000-8000-000000000010',
              occurredAtUtc: '2026-12-15T06:00:00Z',
              actorId: '30000000-0000-4000-8000-000000000009',
              actorRole: 'SYSTEM_ADMIN',
              action: 'USER_UPDATED',
              resourceType: 'USER',
              resourceId: '30000000-0000-4000-8000-000000000001',
              outcome: 'SUCCESS',
              traceId: 'trace-audit-standalone-01',
              redactedDiff: { after: { fullName: 'U*** N***' } },
            },
          ],
          page: 0,
          size: 15,
          totalElements: 1,
          totalPages: 1,
        }),
        { status: 200, headers: { 'content-type': 'application/json' } },
      ),
    );

    render(
      <AuditEventsTable
        resourceType="USER"
        resourceId="30000000-0000-4000-8000-000000000001"
      />,
    );

    expect(await screen.findByText('USER_UPDATED')).toBeInTheDocument();
    expect(screen.getByText('SUCCESS')).toBeInTheDocument();
    expect(screen.getByText(/Page 1 of 1 \(1 events\)/)).toBeInTheDocument();
  });

  it('surfaces network failures via ErrorBanner instead of swallowing them', async () => {
    setInMemoryAccessToken('audit.jwt.token');
    vi.spyOn(globalThis, 'fetch').mockRejectedValue(new TypeError('Failed to fetch'));

    render(
      <AuditEventsTable
        resourceType="USER"
        resourceId="30000000-0000-4000-8000-000000000001"
      />,
    );

    expect(await screen.findByRole('alert')).toHaveTextContent('NETWORK_ERROR');
  });

  it('renders loading and empty states cleanly when no audit events exist', async () => {
    setInMemoryAccessToken('audit.jwt.token');
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(
      new Response(
        JSON.stringify({
          items: [],
          page: 0,
          size: 15,
          totalElements: 0,
          totalPages: 0,
        }),
        { status: 200, headers: { 'content-type': 'application/json' } },
      ),
    );

    render(
      <AuditEventsTable
        resourceType="USER"
        resourceId="30000000-0000-4000-8000-000000000001"
      />,
    );

    expect(screen.getByRole('status')).toHaveTextContent('Loading audit events...');
    expect(
      await screen.findByText('No administrative audit events recorded for this user yet.'),
    ).toBeInTheDocument();
  });
});
