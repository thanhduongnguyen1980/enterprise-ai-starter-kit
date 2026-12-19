import { afterEach, describe, expect, it, vi } from 'vitest';
import {
  apiFetch,
  bumpAuthEpochFromProvider,
  getAuthEpoch,
  registerAccessTokenRefresher,
  registerAuthEpochListener,
  setInMemoryAccessToken,
} from '../client';
import { ApiProblemError } from '../../lib/problemDetailMapper';

describe('apiFetch', () => {
  afterEach(() => {
    setInMemoryAccessToken(null);
    registerAccessTokenRefresher(null);
    vi.restoreAllMocks();
  });

  it('sends Authorization from RAM, credentials include, traceparent, and Idempotency-Key', async () => {
    setInMemoryAccessToken('test-jwt-token');
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValue(
      new Response(JSON.stringify({ ok: true }), {
        status: 200,
        headers: { 'content-type': 'application/json' },
      }),
    );

    const data = await apiFetch<{ ok: boolean }>('/api/v1/fx-deals', {
      method: 'POST',
      body: { currencyPair: 'USD/VND' },
      idempotencyKey: '11111111-1111-4111-8111-111111111111',
    });

    expect(data).toEqual({ ok: true });
    expect(fetchSpy).toHaveBeenCalledTimes(1);
    const [, init] = fetchSpy.mock.calls[0]!;
    expect(init?.credentials).toBe('include');
    const headers = init?.headers as Headers;
    expect(headers.get('Authorization')).toBe('Bearer test-jwt-token');
    expect(headers.get('Idempotency-Key')).toBe('11111111-1111-4111-8111-111111111111');
    expect(headers.get('traceparent')).toMatch(/^00-[0-9a-f]{32}-[0-9a-f]{16}-01$/);
  });

  it('throws typed ApiProblemError on RFC 7807 error response', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(
      new Response(
        JSON.stringify({
          type: 'https://errors.enterprise.internal/maker-checker-violation',
          title: 'Maker-Checker Violation',
          status: 403,
          detail: 'Creator cannot approve own deal.',
          instance: '/api/v1/fx-deals/1/approve',
          errorCode: 'MAKER_CHECKER_VIOLATION',
          traceId: 'trace-xyz',
          errors: [],
        }),
        {
          status: 403,
          headers: { 'content-type': 'application/problem+json' },
        },
      ),
    );

    await expect(apiFetch('/api/v1/fx-deals/1/approve', { method: 'POST' })).rejects.toMatchObject({
      name: 'ApiProblemError',
      problem: {
        status: 403,
        errorCode: 'MAKER_CHECKER_VIOLATION',
        traceId: 'trace-xyz',
      },
    });
    await expect(apiFetch('/api/v1/fx-deals/1/approve', { method: 'POST' })).rejects.toBeInstanceOf(
      ApiProblemError,
    );
  });

  it('refreshes RAM access token once on 401 for protected endpoints and retries request', async () => {
    setInMemoryAccessToken('expired-jwt');
    const refresher = vi.fn(async () => {
      setInMemoryAccessToken('fresh-jwt');
      return 'fresh-jwt';
    });
    registerAccessTokenRefresher(refresher);

    const fetchSpy = vi
      .spyOn(globalThis, 'fetch')
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            type: 'https://errors.enterprise.internal/auth-token-expired',
            title: 'Token Expired',
            status: 401,
            detail: 'Access token expired.',
            instance: '/api/v1/auth/me',
            errorCode: 'AUTH_TOKEN_EXPIRED',
            traceId: 'trace-exp',
            errors: [],
          }),
          { status: 401, headers: { 'content-type': 'application/problem+json' } },
        ),
      )
      .mockResolvedValueOnce(
        new Response(JSON.stringify({ username: 'trader_hcm01' }), {
          status: 200,
          headers: { 'content-type': 'application/json' },
        }),
      );

    const profile = await apiFetch<{ username: string }>('/api/v1/auth/me');

    expect(profile).toEqual({ username: 'trader_hcm01' });
    expect(refresher).toHaveBeenCalledTimes(1);
    expect(fetchSpy).toHaveBeenCalledTimes(2);
    const secondHeaders = fetchSpy.mock.calls[1]![1]?.headers as Headers;
    expect(secondHeaders.get('Authorization')).toBe('Bearer fresh-jwt');
  });

  it('throws REQUEST_TIMEOUT ApiProblemError when timeoutMs elapses', async () => {
    vi.useFakeTimers();
    try {
      vi.spyOn(globalThis, 'fetch').mockImplementation(
        (_input, init) =>
          new Promise<Response>((_resolve, reject) => {
            init?.signal?.addEventListener('abort', () => {
              reject(new DOMException('Aborted', 'AbortError'));
            });
          }),
      );

      const requestPromise = apiFetch('/api/v1/auth/refresh', {
        method: 'POST',
        skipAuthRefresh: true,
        timeoutMs: 50,
      });
      const assertion = expect(requestPromise).rejects.toMatchObject({
        name: 'ApiProblemError',
        problem: {
          status: 504,
          errorCode: 'REQUEST_TIMEOUT',
        },
      });

      await vi.advanceTimersByTimeAsync(60);
      await assertion;
    } finally {
      vi.useRealTimers();
    }
  });

  it('maps non-JSON HTTP 504 proxy responses to GATEWAY_TIMEOUT', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce(
      new Response('Gateway Timeout', {
        status: 504,
        headers: { 'content-type': 'text/plain' },
      }),
    );

    await expect(apiFetch('/api/v1/auth/login', { method: 'POST', skipAuthRefresh: true })).rejects.toMatchObject({
      name: 'ApiProblemError',
      problem: {
        status: 504,
        errorCode: 'GATEWAY_TIMEOUT',
        title: 'Backend Request Timed Out',
      },
    });
  });

  it('increments authEpoch and notifies listeners on bumpAuthEpochFromProvider', () => {
    const before = getAuthEpoch();
    const listener = vi.fn();
    const unsubscribe = registerAuthEpochListener(listener);
    try {
      bumpAuthEpochFromProvider();
      expect(getAuthEpoch()).toBe(before + 1);
      expect(listener).toHaveBeenCalledTimes(1);
    } finally {
      unsubscribe();
    }
  });
});
