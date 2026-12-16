import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { setInMemoryAccessToken } from '../../../api/client';
import { AuthProvider } from '../../auth/context/AuthProvider';
import type { UserProfile } from '../../auth/types';
import { UserManagementPanel } from '../components/UserManagementPanel';

const ADMIN_USER: UserProfile = {
  userId: '30000000-0000-4000-8000-000000000009',
  username: 'admin01',
  fullName: 'Doan Hai Nam (Synthetic)',
  roles: ['SYSTEM_ADMIN'],
  authorities: [
    'USER_READ',
    'USER_CREATE',
    'USER_UPDATE',
    'USER_LOCK',
    'USER_PASSWORD_RESET',
    'USER_ROLE_ASSIGN',
    'ROLE_READ',
    'ROLE_CREATE',
    'ROLE_UPDATE',
    'ROLE_DELETE',
    'ROLE_PERMISSION_UPDATE',
    'AUDIT_READ',
    'SESSION_GLOBAL_READ',
    'SESSION_REVOKE',
    'BOOK_STP_UPDATE',
  ],
  desks: [],
  mustChangePassword: false,
};

const AUDITOR_USER: UserProfile = {
  userId: '30000000-0000-4000-8000-000000000008',
  username: 'auditor01',
  fullName: 'Bui Quang Vinh (Synthetic)',
  roles: ['AUDITOR'],
  authorities: ['USER_READ', 'AUDIT_READ', 'FX_DEAL_READ'],
  desks: [],
  mustChangePassword: false,
};

const ROLES_CATALOG = [
  {
    roleId: '10000000-0000-4000-8000-000000000001',
    code: 'FO_TRADER',
    name: 'Front Office FX Trader',
    description: null,
    isSystem: true,
    permissionPolicy: 'MODIFIABLE_WITH_SOD' as const,
    status: 'ACTIVE' as const,
    version: 0,
    assignedUserCount: 1,
    authorities: ['FX_DEAL_CREATE', 'FX_DEAL_READ'],
  },
  {
    roleId: '10000000-0000-4000-8000-000000000003',
    code: 'MO_RISK',
    name: 'Middle Office Risk Officer',
    description: null,
    isSystem: true,
    permissionPolicy: 'MODIFIABLE_WITH_SOD' as const,
    status: 'ACTIVE' as const,
    version: 0,
    assignedUserCount: 1,
    authorities: ['FX_DEAL_GLOBAL_READ'],
  },
];

const DESKS_CATALOG = [
  {
    deskId: '20000000-0000-4000-8000-000000000001',
    code: 'FX_HCM',
    name: 'Ho Chi Minh FX Spot Desk',
    legalEntityCode: 'VN_HO',
    status: 'ACTIVE' as const,
  },
];

const SAMPLE_TRADER_SUMMARY = {
  userId: '30000000-0000-4000-8000-000000000001',
  username: 'trader_hcm01',
  fullName: 'Nguyen Minh An (Synthetic)',
  email: 'trader.hcm01@tfx.local',
  status: 'ACTIVE' as const,
  lockType: 'NONE' as const,
  mustChangePassword: false,
  roles: ['FO_TRADER'],
  desks: [
    {
      deskId: '20000000-0000-4000-8000-000000000001',
      code: 'FX_HCM',
      name: 'Ho Chi Minh FX Spot Desk',
    },
  ],
  lastLoginAtUtc: '2026-12-15T04:00:00Z',
  createdAtUtc: '2026-12-14T08:00:00Z',
  updatedAtUtc: '2026-12-14T08:00:00Z',
  version: 0,
};

const SAMPLE_TRADER_DETAIL = {
  ...SAMPLE_TRADER_SUMMARY,
  failedLoginAttempts: 0,
  lockedUntilUtc: null,
  lockedAtUtc: null,
  lockedBy: null,
  lockedReason: null,
  tempPasswordExpiresAtUtc: null,
  passwordChangedAtUtc: null,
  authorities: ['FX_DEAL_CREATE', 'FX_DEAL_READ'],
  activeSessionCount: 1,
  createdBy: ADMIN_USER.userId,
  updatedBy: ADMIN_USER.userId,
};

function jsonResponse(body: unknown, status = 200, contentType = 'application/json'): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'content-type': contentType },
  });
}

describe('UserManagementPanel', () => {
  afterEach(() => {
    setInMemoryAccessToken(null);
    vi.restoreAllMocks();
  });

  it('allows SYSTEM_ADMIN to list users, create a user with one-time password banner, lock account, and view audit history', async () => {
    setInMemoryAccessToken('admin.jwt.token');

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;
      const method = init?.method ?? 'GET';

      if (url.endsWith('/api/v1/users/roles')) {
        return jsonResponse(ROLES_CATALOG);
      }
      if (url.endsWith('/api/v1/users/desks')) {
        return jsonResponse(DESKS_CATALOG);
      }
      if (url.includes('/api/v1/users') && method === 'POST' && url.endsWith('/api/v1/users')) {
        return jsonResponse(
          {
            user: {
              ...SAMPLE_TRADER_DETAIL,
              userId: '30000000-0000-4000-8000-000000000099',
              username: 'trader_hcm03',
              fullName: 'Tran Van C',
              email: 'trader.hcm03@tfx.local',
              mustChangePassword: true,
            },
            temporaryPassword: 'OneTime#2026Temp!',
            temporaryPasswordExpiresAtUtc: '2026-12-16T04:00:00Z',
          },
          201,
        );
      }
      if (url.endsWith(`/api/v1/users/${SAMPLE_TRADER_SUMMARY.userId}`) && method === 'GET') {
        return jsonResponse(SAMPLE_TRADER_DETAIL);
      }
      if (url.endsWith(`/api/v1/users/${SAMPLE_TRADER_SUMMARY.userId}/lock`) && method === 'POST') {
        return jsonResponse({
          ...SAMPLE_TRADER_DETAIL,
          status: 'LOCKED',
          lockType: 'PERMANENT_ADMIN',
          lockedReason: 'Security review',
          lockedAtUtc: '2026-12-15T05:00:00Z',
          lockedBy: ADMIN_USER.userId,
          activeSessionCount: 0,
          version: 1,
        });
      }
      if (url.includes('/api/v1/audit-events')) {
        return jsonResponse({
          items: [
            {
              eventId: '50000000-0000-4000-8000-000000000001',
              occurredAtUtc: '2026-12-15T05:00:00Z',
              actorId: ADMIN_USER.userId,
              actorRole: 'SYSTEM_ADMIN',
              action: 'USER_LOCKED',
              resourceType: 'USER',
              resourceId: SAMPLE_TRADER_SUMMARY.userId,
              outcome: 'SUCCESS',
              traceId: 'trace-audit-lock-01',
              redactedDiff: { reason: 'Security review' },
            },
          ],
          page: 0,
          size: 15,
          totalElements: 1,
          totalPages: 1,
        });
      }
      if (url.startsWith('/api/v1/users')) {
        return jsonResponse({
          items: [SAMPLE_TRADER_SUMMARY],
          page: 0,
          size: 20,
          totalElements: 1,
          totalPages: 1,
        });
      }
      return jsonResponse({}, 404);
    });

    render(
      <AuthProvider initialUser={ADMIN_USER} skipInitialRefresh>
        <UserManagementPanel />
      </AuthProvider>,
    );

    expect(await screen.findByText('Nguyen Minh An (Synthetic)')).toBeInTheDocument();

    // Create User flow
    fireEvent.click(screen.getByRole('button', { name: '+ Create User' }));
    fireEvent.change(screen.getByLabelText('Username'), { target: { value: 'trader_hcm03' } });
    fireEvent.change(screen.getByLabelText('Work Email'), { target: { value: 'trader.hcm03@tfx.local' } });
    fireEvent.change(screen.getByLabelText('Full Name'), { target: { value: 'Tran Van C' } });
    fireEvent.click(screen.getByRole('checkbox', { name: /FO_TRADER/i }));
    fireEvent.click(screen.getByRole('checkbox', { name: /FX_HCM/i }));
    fireEvent.click(screen.getByRole('button', { name: 'Create User' }));

    expect(await screen.findByTestId('one-time-temporary-password')).toHaveTextContent('OneTime#2026Temp!');
    fireEvent.click(screen.getByRole('button', { name: 'Dismiss' }));
    expect(screen.queryByTestId('one-time-temporary-password')).not.toBeInTheDocument();

    // Lock user & inspect Audit History
    fireEvent.click(screen.getByRole('button', { name: 'Lock / Reset' }));
    const lockReasonInput = await screen.findByLabelText('Lock Reason (Required)');
    fireEvent.change(lockReasonInput, { target: { value: 'Security review' } });
    fireEvent.click(screen.getByRole('button', { name: 'Lock Account Immediately' }));

    expect(
      await screen.findByText('User account locked and all active sessions revoked immediately.'),
    ).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Audit History' }));
    expect(await screen.findByText('USER_LOCKED')).toBeInTheDocument();
  });

  it('renders AUDITOR in read-only mode without Create or Lock mutation controls', async () => {
    setInMemoryAccessToken('auditor.jwt.token');

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;
      if (url.endsWith('/api/v1/users/roles')) return jsonResponse(ROLES_CATALOG);
      if (url.endsWith('/api/v1/users/desks')) return jsonResponse(DESKS_CATALOG);
      if (url.endsWith(`/api/v1/users/${SAMPLE_TRADER_SUMMARY.userId}`)) {
        return jsonResponse(SAMPLE_TRADER_DETAIL);
      }
      return jsonResponse({
        items: [SAMPLE_TRADER_SUMMARY],
        page: 0,
        size: 20,
        totalElements: 1,
        totalPages: 1,
      });
    });

    render(
      <AuthProvider initialUser={AUDITOR_USER} skipInitialRefresh>
        <UserManagementPanel />
      </AuthProvider>,
    );

    expect(await screen.findByText('Read-Only (Auditor)')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: '+ Create User' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Lock / Reset' })).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Inspect' }));
    expect(await screen.findByText('Read-Only Audit Mode')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Save Profile Changes' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Lock & Password' })).not.toBeInTheDocument();
  });

  it('displays RFC 7807 ROLE_SOD_VIOLATION error banner with traceId on conflicting role create', async () => {
    setInMemoryAccessToken('admin.jwt.token');

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;
      if (url.endsWith('/api/v1/users/roles')) return jsonResponse(ROLES_CATALOG);
      if (url.endsWith('/api/v1/users/desks')) return jsonResponse(DESKS_CATALOG);
      if (url.endsWith('/api/v1/users') && init?.method === 'POST') {
        return jsonResponse(
          {
            type: 'https://errors.enterprise.internal/role-sod-violation',
            title: 'Role Segregation of Duties Violation',
            status: 422,
            detail: 'FO_TRADER and MO_RISK cannot be assigned to the same user.',
            instance: '/api/v1/users',
            errorCode: 'ROLE_SOD_VIOLATION',
            traceId: 'trace-sod-422',
            errors: [],
          },
          422,
          'application/problem+json',
        );
      }
      return jsonResponse({
        items: [],
        page: 0,
        size: 20,
        totalElements: 0,
        totalPages: 0,
      });
    });

    render(
      <AuthProvider initialUser={ADMIN_USER} skipInitialRefresh>
        <UserManagementPanel />
      </AuthProvider>,
    );

    await screen.findByText('No users matched the current filter criteria.');
    fireEvent.click(screen.getByRole('button', { name: '+ Create User' }));
    fireEvent.change(screen.getByLabelText('Username'), { target: { value: 'sod_test' } });
    fireEvent.change(screen.getByLabelText('Work Email'), { target: { value: 'sod@tfx.local' } });
    fireEvent.change(screen.getByLabelText('Full Name'), { target: { value: 'SoD Test' } });
    fireEvent.click(screen.getByRole('checkbox', { name: /FO_TRADER/i }));
    fireEvent.click(screen.getByRole('checkbox', { name: /MO_RISK/i }));
    fireEvent.click(screen.getByRole('checkbox', { name: /FX_HCM/i }));
    fireEvent.click(screen.getByRole('button', { name: 'Create User' }));

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent('ROLE_SOD_VIOLATION');
    });
    expect(screen.getByRole('alert')).toHaveTextContent('trace-sod-422');
  });

  it('displays loading state and surfaces network error via ErrorBanner when directory fails to load', async () => {
    setInMemoryAccessToken('admin.jwt.token');

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;
      if (url.endsWith('/api/v1/users/roles')) return jsonResponse(ROLES_CATALOG);
      if (url.endsWith('/api/v1/users/desks')) return jsonResponse(DESKS_CATALOG);
      throw new TypeError('Failed to fetch');
    });

    render(
      <AuthProvider initialUser={ADMIN_USER} skipInitialRefresh>
        <UserManagementPanel />
      </AuthProvider>,
    );

    expect(screen.getByRole('status')).toHaveTextContent('Loading user directory...');
    expect(await screen.findByRole('alert')).toHaveTextContent('NETWORK_ERROR');
  });
});
