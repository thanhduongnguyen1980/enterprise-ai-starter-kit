import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import {
  getInMemoryAccessToken,
  registerAccessTokenRefresher,
  setInMemoryAccessToken,
} from '../../../api/client';
import { AppRoutes } from '../../../routes/AppRoutes';
import { RouterProvider } from '../../../routes/RouterContext';
import { AuthProvider, hasSessionHint, setSessionHint } from '../context/AuthProvider';

const SAMPLE_LOGIN_RESPONSE = {
  accessToken: 'rs256.synthetic.access.jwt',
  tokenType: 'Bearer' as const,
  expiresInSeconds: 900,
  user: {
    userId: '30000000-0000-4000-8000-000000000001',
    username: 'trader_hcm01',
    fullName: 'Nguyen Minh An (Synthetic)',
    roles: ['FO_TRADER'],
    authorities: ['FX_DEAL_CREATE', 'FX_DEAL_READ', 'REF_DATA_READ'],
    desks: [
      {
        deskId: '20000000-0000-4000-8000-000000000001',
        code: 'FX_HCM',
        name: 'Ho Chi Minh FX Spot Desk',
      },
    ],
    mustChangePassword: false,
  },
};

const SAMPLE_SESSIONS = [
  {
    sessionId: '40000000-0000-4000-8000-000000000001',
    status: 'ACTIVE' as const,
    issuedAtUtc: '2026-12-14T08:00:00Z',
    expiresAtUtc: '2026-12-14T16:00:00Z',
    clientIpMasked: '10.0.x.x',
    userAgentSummary: 'Chrome/131',
    current: true,
  },
];

function jsonResponse(body: unknown, status = 200, contentType = 'application/json'): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'content-type': contentType },
  });
}

describe('Auth flow and ProtectedRoute', () => {
  afterEach(() => {
    setSessionHint(false);
    setInMemoryAccessToken(null);
    registerAccessTokenRefresher(null);
    vi.restoreAllMocks();
  });

  it('renders /login immediately for first-time visitors without calling /api/v1/auth/refresh', async () => {
    const fetchSpy = vi.spyOn(globalThis, 'fetch');

    render(
      <RouterProvider initialPath="/login">
        <AuthProvider>
          <AppRoutes />
        </AuthProvider>
      </RouterProvider>,
    );

    expect(screen.getByRole('button', { name: 'Sign in' })).toBeInTheDocument();
    expect(fetchSpy).not.toHaveBeenCalled();
    expect(hasSessionHint()).toBe(false);
  });

  it('shows authenticating status (not restoring session) when session hint exists and handles timeout on /login', async () => {
    setSessionHint(true);
    let rejectRefresh: ((reason?: unknown) => void) | undefined;
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockImplementation(
      () =>
        new Promise<Response>((_resolve, reject) => {
          rejectRefresh = reject;
        }),
    );

    render(
      <RouterProvider initialPath="/">
        <AuthProvider>
          <AppRoutes />
        </AuthProvider>
      </RouterProvider>,
    );

    expect(screen.getByRole('status')).toHaveTextContent('Authenticating user...');
    expect(screen.queryByText(/Restoring secure session/i)).not.toBeInTheDocument();
    expect(fetchSpy).toHaveBeenCalledWith(
      '/api/v1/auth/refresh',
      expect.objectContaining({ method: 'POST', credentials: 'include' }),
    );

    const { ApiProblemError } = await import('../../../lib/problemDetailMapper');
    rejectRefresh?.(
      new ApiProblemError({
        type: 'https://errors.enterprise.internal/request-timeout',
        title: 'Backend Request Timed Out',
        status: 504,
        detail: 'Timed out.',
        instance: '/api/v1/auth/refresh',
        errorCode: 'REQUEST_TIMEOUT',
        traceId: 'client-timeout',
        errors: [],
      }),
    );

    expect(await screen.findByRole('button', { name: 'Sign in' })).toBeInTheDocument();
    expect(screen.getByRole('status')).toHaveTextContent(
      'Authentication timed out while connecting to the backend server.',
    );
    expect(hasSessionHint()).toBe(false);
  });

  it('keeps login form visible immediately on /login even while background session verification runs', () => {
    setSessionHint(true);
    vi.spyOn(globalThis, 'fetch').mockImplementation(() => new Promise<Response>(() => {}));

    render(
      <RouterProvider initialPath="/login">
        <AuthProvider>
          <AppRoutes />
        </AuthProvider>
      </RouterProvider>,
    );

    expect(screen.getByRole('button', { name: 'Sign in' })).toBeInTheDocument();
    expect(screen.getByRole('status')).toHaveTextContent(
      'Authenticating user with the backend server.',
    );
    expect(screen.queryByText(/Checking session/i)).not.toBeInTheDocument();
  });

  it('redirects unauthenticated visitors on protected routes to /login without flashing workspace', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce(
      jsonResponse(
        {
          type: 'https://errors.enterprise.internal/auth-token-expired',
          title: 'Token Expired',
          status: 401,
          detail: 'Refresh token cookie is missing.',
          instance: '/api/v1/auth/refresh',
          errorCode: 'AUTH_TOKEN_EXPIRED',
          traceId: 'trace-init-401',
          errors: [],
        },
        401,
        'application/problem+json',
      ),
    );

    render(
      <RouterProvider initialPath="/">
        <AuthProvider>
          <AppRoutes />
        </AuthProvider>
      </RouterProvider>,
    );

    expect(await screen.findByRole('button', { name: 'Sign in' })).toBeInTheDocument();
    expect(screen.queryByText('Active Sessions')).not.toBeInTheDocument();
    expect(getInMemoryAccessToken()).toBeNull();
  });

  it('logs in, keeps JWT only in RAM (never localStorage), displays profile/sessions, and signs out cleanly', async () => {
    const storageSetItemSpy = vi.spyOn(Storage.prototype, 'setItem');
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;
      if (url.endsWith('/api/v1/auth/refresh')) {
        return jsonResponse({ errorCode: 'AUTH_TOKEN_EXPIRED' }, 401, 'application/problem+json');
      }
      if (url.endsWith('/api/v1/auth/login')) {
        return jsonResponse(SAMPLE_LOGIN_RESPONSE, 200);
      }
      if (url.endsWith('/api/v1/auth/sessions')) {
        return jsonResponse(SAMPLE_SESSIONS, 200);
      }
      if (url.endsWith('/api/v1/auth/logout')) {
        return new Response(null, { status: 204 });
      }
      return jsonResponse({}, 404);
    });

    render(
      <RouterProvider initialPath="/">
        <AuthProvider>
          <AppRoutes />
        </AuthProvider>
      </RouterProvider>,
    );

    const signInButton = await screen.findByRole('button', { name: 'Sign in' });
    fireEvent.change(screen.getByLabelText('Username'), { target: { value: 'trader_hcm01' } });
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'Synthetic#2026Login!' } });
    fireEvent.click(signInButton);

    expect(await screen.findByText('Authenticated Principal')).toBeInTheDocument();
    expect(screen.getByText('FX_HCM — Ho Chi Minh FX Spot Desk')).toBeInTheDocument();
    expect(await screen.findByText('10.0.x.x')).toBeInTheDocument();

    // Verify ADR-0002 / frontend/AGENTS.md: JWT strictly in RAM, zero Web Storage writes
    expect(getInMemoryAccessToken()).toBe('rs256.synthetic.access.jwt');
    expect(storageSetItemSpy).not.toHaveBeenCalled();

    // Sign out clears RAM token and returns to login screen
    fireEvent.click(screen.getByRole('button', { name: 'Sign out' }));
    expect(await screen.findByRole('button', { name: 'Sign in' })).toBeInTheDocument();
    expect(getInMemoryAccessToken()).toBeNull();
    expect(fetchSpy).toHaveBeenCalledWith(
      '/api/v1/auth/logout',
      expect.objectContaining({ method: 'POST', credentials: 'include' }),
    );
  });

  it('displays server 401 RFC 7807 error when credentials are invalid', async () => {
    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;
      if (url.endsWith('/api/v1/auth/refresh')) {
        return jsonResponse({ errorCode: 'AUTH_TOKEN_EXPIRED' }, 401, 'application/problem+json');
      }
      return jsonResponse(
        {
          type: 'https://errors.enterprise.internal/auth-invalid-credentials',
          title: 'Authentication Failed',
          status: 401,
          detail: 'Invalid username or password.',
          instance: '/api/v1/auth/login',
          errorCode: 'AUTH_INVALID_CREDENTIALS',
          traceId: 'trace-bad-cred',
          errors: [],
        },
        401,
        'application/problem+json',
      );
    });

    render(
      <RouterProvider initialPath="/login">
        <AuthProvider>
          <AppRoutes />
        </AuthProvider>
      </RouterProvider>,
    );

    const signInButton = await screen.findByRole('button', { name: 'Sign in' });
    fireEvent.change(screen.getByLabelText('Username'), { target: { value: 'trader_hcm01' } });
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'WrongPass#123' } });
    fireEvent.click(signInButton);

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent('AUTH_INVALID_CREDENTIALS');
    });
    expect(screen.getByRole('alert')).toHaveTextContent('trace-bad-cred');
    expect(getInMemoryAccessToken()).toBeNull();
  });
});
