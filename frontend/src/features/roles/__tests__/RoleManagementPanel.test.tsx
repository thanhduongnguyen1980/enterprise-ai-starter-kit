import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { setInMemoryAccessToken } from '../../../api/client';
import { AuthProvider } from '../../auth/context/AuthProvider';
import type { UserProfile } from '../../auth/types';
import { RoleManagementPanel } from '../components/RoleManagementPanel';

const ADMIN_USER: UserProfile = {
  userId: '30000000-0000-4000-8000-000000000009',
  username: 'admin01',
  fullName: 'Doan Hai Nam (Synthetic)',
  roles: ['SYSTEM_ADMIN'],
  authorities: [
    'ROLE_READ',
    'ROLE_CREATE',
    'ROLE_UPDATE',
    'ROLE_DELETE',
    'ROLE_PERMISSION_UPDATE',
    'AUDIT_READ',
  ],
  desks: [],
  mustChangePassword: false,
};

const AUDITOR_USER: UserProfile = {
  userId: '30000000-0000-4000-8000-000000000008',
  username: 'auditor01',
  fullName: 'Bui Quang Vinh (Synthetic)',
  roles: ['AUDITOR'],
  authorities: ['ROLE_READ', 'AUDIT_READ'],
  desks: [],
  mustChangePassword: false,
};

const PERMISSIONS_CATALOG = [
  {
    permissionId: '40000000-0000-4000-8000-000000000001',
    code: 'USER_READ',
    resource: 'USER',
    action: 'READ',
    scope: 'GLOBAL' as const,
    description: 'View user directory',
    sensitive: false,
    active: true,
  },
  {
    permissionId: '40000000-0000-4000-8000-000000000005',
    code: 'USER_PASSWORD_RESET',
    resource: 'USER',
    action: 'UPDATE',
    scope: 'GLOBAL' as const,
    description: 'Reset user password',
    sensitive: true,
    active: true,
  },
];

const CUSTOM_ROLE_ID = '10000000-0000-4000-8000-000000000099';
const CUSTOM_ROLE_SUMMARY = {
  roleId: CUSTOM_ROLE_ID,
  code: 'HELPDESK_OPS',
  name: 'IT Helpdesk Operator',
  description: 'Password resets only',
  isSystem: false,
  permissionPolicy: 'CUSTOM' as const,
  status: 'ACTIVE' as const,
  version: 0,
  assignedUserCount: 2,
  authorities: ['USER_READ'],
};

const CUSTOM_ROLE_DETAIL = {
  ...CUSTOM_ROLE_SUMMARY,
  activeSessionCount: 2,
  createdAtUtc: '2026-12-16T00:00:00Z',
  updatedAtUtc: '2026-12-16T00:00:00Z',
};

function jsonResponse(body: unknown, status = 200, contentType = 'application/json'): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'content-type': contentType },
  });
}

describe('RoleManagementPanel', () => {
  afterEach(() => {
    setInMemoryAccessToken(null);
    vi.restoreAllMocks();
  });

  it('allows SYSTEM_ADMIN to create a custom role and update permissions with session revocation feedback', async () => {
    setInMemoryAccessToken('admin.jwt.token');

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;
      const method = init?.method ?? 'GET';

      if (url.endsWith('/api/v1/permissions')) {
        return jsonResponse(PERMISSIONS_CATALOG);
      }
      if (url.endsWith('/api/v1/roles') && method === 'GET') {
        return jsonResponse([CUSTOM_ROLE_SUMMARY]);
      }
      if (url.endsWith('/api/v1/roles') && method === 'POST') {
        return jsonResponse(
          {
            ...CUSTOM_ROLE_DETAIL,
            roleId: '10000000-0000-4000-8000-000000000100',
            code: 'DESK_VIEWER',
            name: 'Desk Viewer',
            assignedUserCount: 0,
            activeSessionCount: 0,
            authorities: [],
          },
          201,
        );
      }
      if (url.endsWith(`/api/v1/roles/${CUSTOM_ROLE_ID}`) && method === 'GET') {
        return jsonResponse(CUSTOM_ROLE_DETAIL);
      }
      if (url.endsWith('/api/v1/roles/10000000-0000-4000-8000-000000000100') && method === 'GET') {
        return jsonResponse({
          ...CUSTOM_ROLE_DETAIL,
          roleId: '10000000-0000-4000-8000-000000000100',
          code: 'DESK_VIEWER',
          name: 'Desk Viewer',
          assignedUserCount: 0,
          activeSessionCount: 0,
          authorities: [],
        });
      }
      if (url.endsWith(`/api/v1/roles/${CUSTOM_ROLE_ID}/permissions`) && method === 'PUT') {
        return jsonResponse({
          role: {
            ...CUSTOM_ROLE_DETAIL,
            version: 1,
            activeSessionCount: 0,
            authorities: ['USER_PASSWORD_RESET', 'USER_READ'],
          },
          affectedUsersCount: 2,
          revokedSessionsCount: 2,
        });
      }
      return jsonResponse({}, 404);
    });

    render(
      <AuthProvider initialUser={ADMIN_USER} skipInitialRefresh>
        <RoleManagementPanel />
      </AuthProvider>,
    );

    expect(await screen.findByText(/Immediate Session Revocation Impact/i)).toBeInTheDocument();

    // Toggle USER_PASSWORD_RESET and save
    fireEvent.click(screen.getByRole('checkbox', { name: /USER_PASSWORD_RESET/i }));
    fireEvent.change(screen.getByLabelText('Audit Reason for Permission Change (Required)'), {
      target: { value: 'Approved Ticket #510' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Save Permissions & Revoke Sessions' }));

    // Wait for success message to appear - use findByText with a longer timeout
    // The success message is rendered in a StatusBanner (MessageBar) which may split text across nodes
    await waitFor(() => {
      expect(screen.getByText((content) => content?.includes('revoked sessions: 2'))).toBeInTheDocument();
    }, { timeout: 15000, interval: 100 });

    // Create Custom Role flow
    fireEvent.click(screen.getByRole('button', { name: '+ Create Custom Role' }));
    fireEvent.change(screen.getByLabelText('Role Code (UPPER_SNAKE_CASE)'), {
      target: { value: 'DESK_VIEWER' },
    });
    fireEvent.change(screen.getByLabelText('Display Name'), {
      target: { value: 'Desk Viewer' },
    });
    fireEvent.change(screen.getByLabelText('Audit Reason (Required)'), {
      target: { value: 'Ticket #511' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Create Role' }));

    await waitFor(() => {
      expect(screen.getByText(/Custom role DESK_VIEWER created with 0 permissions/i)).toBeInTheDocument();
    });
  });

  it('renders AUDITOR in read-only mode without mutation controls', async () => {
    setInMemoryAccessToken('auditor.jwt.token');

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;
      if (url.endsWith('/api/v1/permissions')) return jsonResponse(PERMISSIONS_CATALOG);
      if (url.endsWith('/api/v1/roles')) return jsonResponse([CUSTOM_ROLE_SUMMARY]);
      if (url.endsWith(`/api/v1/roles/${CUSTOM_ROLE_ID}`)) return jsonResponse(CUSTOM_ROLE_DETAIL);
      return jsonResponse({}, 404);
    });

    render(
      <AuthProvider initialUser={AUDITOR_USER} skipInitialRefresh>
        <RoleManagementPanel />
      </AuthProvider>,
    );

    expect(await screen.findByText('Read-Only')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: '+ Create Custom Role' })).not.toBeInTheDocument();
    expect(
      screen.queryByRole('button', { name: 'Save Permissions & Revoke Sessions' }),
    ).not.toBeInTheDocument();
  });

  it('renders empty and error states cleanly when loading roles', async () => {
    setInMemoryAccessToken('admin.jwt.token');

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;
      if (url.endsWith('/api/v1/permissions')) return jsonResponse(PERMISSIONS_CATALOG);
      if (url.endsWith('/api/v1/roles')) return jsonResponse([]);
      return jsonResponse({}, 404);
    });

    const { unmount } = render(
      <AuthProvider initialUser={ADMIN_USER} skipInitialRefresh>
        <RoleManagementPanel />
      </AuthProvider>,
    );

    expect(screen.getByRole('status')).toHaveTextContent('Loading roles and permission catalog...');
    expect(await screen.findByText('No roles found.')).toBeInTheDocument();
    unmount();

    vi.spyOn(globalThis, 'fetch').mockRejectedValue(new TypeError('Failed to fetch'));

    render(
      <AuthProvider initialUser={ADMIN_USER} skipInitialRefresh>
        <RoleManagementPanel />
      </AuthProvider>,
    );

    expect(await screen.findByRole('alert')).toHaveTextContent('NETWORK_ERROR');
  });

  it('supports matrix/grouped toggle, search, filter tabs, and live diff summary', async () => {
    setInMemoryAccessToken('admin.jwt.token');

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;
      if (url.endsWith('/api/v1/permissions')) return jsonResponse(PERMISSIONS_CATALOG);
      if (url.endsWith('/api/v1/roles')) return jsonResponse([CUSTOM_ROLE_SUMMARY]);
      if (url.endsWith(`/api/v1/roles/${CUSTOM_ROLE_ID}`)) return jsonResponse(CUSTOM_ROLE_DETAIL);
      return jsonResponse({}, 404);
    });

    render(
      <AuthProvider initialUser={ADMIN_USER} skipInitialRefresh>
        <RoleManagementPanel />
      </AuthProvider>,
    );

    // Default Matrix view
    expect(await screen.findByRole('table', { name: 'Role permission matrix' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Matrix' })).toHaveAttribute('aria-pressed', 'true');

    // Toggle USER_PASSWORD_RESET -> live diff shows +1 added
    fireEvent.click(screen.getByRole('checkbox', { name: /USER_PASSWORD_RESET/i }));
    expect(screen.getByText('+1 added')).toBeInTheDocument();

    // Filter to Changed tab -> shows only USER_PASSWORD_RESET
    fireEvent.click(screen.getByRole('tab', { name: /Changed \(1\)/i }));
    expect(screen.getByRole('checkbox', { name: /USER_PASSWORD_RESET/i })).toBeInTheDocument();
    expect(screen.queryByRole('checkbox', { name: /USER_READ/i })).not.toBeInTheDocument();

    // Switch to Grouped accordion view -> shows description
    fireEvent.click(screen.getByRole('button', { name: 'Grouped' }));
    expect(screen.getByText('Reset user password')).toBeInTheDocument();

    // Search with no matches -> empty state + Clear filters restores catalog
    fireEvent.change(screen.getByLabelText('Filter permissions'), {
      target: { value: 'NONEXISTENT_CODE' },
    });
    expect(screen.getByText('No permissions match the current search or filter.')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Clear filters' }));
    expect(screen.getByRole('checkbox', { name: /USER_READ/i })).toBeInTheDocument();
  });
});
